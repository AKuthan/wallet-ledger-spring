package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class TransferApiIntegrationTest extends AbstractIntegrationTest {

  private Customer alice;
  private Wallet source;
  private Wallet target;
  private String aliceToken;

  @BeforeEach
  void setUp() {
    alice = fixtures.customer();
    Customer bob = fixtures.customer();
    source = fixtures.fundedWallet(alice, "100.00", CurrencyCode.EUR);
    target = fixtures.wallet(bob, CurrencyCode.EUR);
    aliceToken = fixtures.tokenFor(alice);
  }

  @Test
  void transferMovesMoneyAndCanBeReadBack() throws Exception {
    String body =
        postTransfer(aliceToken, newKey(), source.id(), target.id(), "40.00")
            .andExpect(status().isCreated())
            .andExpect(header().string("Idempotent-Replayed", "false"))
            .andExpect(header().exists("X-Correlation-Id"))
            .andExpect(jsonPath("$.status").value("COMPLETED"))
            .andExpect(jsonPath("$.amount").value(40.00))
            .andExpect(jsonPath("$.currency").value("EUR"))
            .andExpect(jsonPath("$.completedAt", notNullValue()))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String transferId = JsonPath.read(body, "$.id");

    assertThat(fixtures.balance(source)).isEqualByComparingTo("60.00");
    assertThat(fixtures.balance(target)).isEqualByComparingTo("40.00");
    mvc.perform(
            get("/api/v1/transfers/{id}", transferId).header(HttpHeaders.AUTHORIZATION, aliceToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(transferId));
  }

  @Test
  void repeatingARequestWithTheSameKeyReturnsTheOriginalResultAndMovesNoMoneyTwice()
      throws Exception {
    String key = newKey();

    String first =
        postTransfer(aliceToken, key, source.id(), target.id(), "40.00")
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String second =
        postTransfer(aliceToken, key, source.id(), target.id(), "40.00")
            .andExpect(status().isOk())
            .andExpect(header().string("Idempotent-Replayed", "true"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    assertThat(second).isEqualTo(first);
    assertThat(fixtures.balance(source)).isEqualByComparingTo("60.00");
    assertThat(fixtures.balance(target)).isEqualByComparingTo("40.00");
    assertThat(transferCount(key)).isEqualTo(1);
    assertThat(ledgerEntryCount(UUID.fromString(JsonPath.read(first, "$.id")))).isEqualTo(2);
  }

  @Test
  void replayStillWorksAfterTheKeyHasExpiredFromRedis() throws Exception {
    String key = newKey();
    postTransfer(aliceToken, key, source.id(), target.id(), "40.00")
        .andExpect(status().isCreated());

    fixtures.forgetIdempotencyKey(alice, key);

    postTransfer(aliceToken, key, source.id(), target.id(), "40.00")
        .andExpect(status().isOk())
        .andExpect(header().string("Idempotent-Replayed", "true"));
    assertThat(fixtures.balance(source)).isEqualByComparingTo("60.00");
  }

  @Test
  void reusingAKeyForADifferentRequestIsRejected() throws Exception {
    String key = newKey();
    postTransfer(aliceToken, key, source.id(), target.id(), "40.00")
        .andExpect(status().isCreated());

    postTransfer(aliceToken, key, source.id(), target.id(), "41.00")
        .andExpect(status().isUnprocessableEntity())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("idempotency-key-reuse"));
    assertThat(fixtures.balance(source)).isEqualByComparingTo("60.00");
  }

  @Test
  void insufficientFundsIsRecordedAsAFailedTransferAndReplayedIdentically() throws Exception {
    String key = newKey();

    for (int attempt = 0; attempt < 2; attempt++) {
      postTransfer(aliceToken, key, source.id(), target.id(), "100.01")
          .andExpect(status().isUnprocessableEntity())
          .andExpect(jsonPath("$.code").value("transfer-rejected"))
          .andExpect(jsonPath("$.reason").value("INSUFFICIENT_FUNDS"))
          .andExpect(jsonPath("$.transferId", notNullValue()));
    }

    assertThat(fixtures.balance(source)).isEqualByComparingTo("100.00");
    assertThat(transferCount(key)).isEqualTo(1);
  }

  @Test
  void missingIdempotencyKeyIsABadRequest() throws Exception {
    mvc.perform(
            post("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"sourceWalletId":"%s","targetWalletId":"%s","amount":1.00,"currency":"EUR"}
                    """
                        .formatted(source.id(), target.id())))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
  }

  @Test
  void invalidBodyReturnsProblemDetailsListingEveryInvalidField() throws Exception {
    mvc.perform(
            post("/api/v1/transfers")
                .header(HttpHeaders.AUTHORIZATION, aliceToken)
                .header("Idempotency-Key", newKey())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"sourceWalletId":"%s","amount":-5.123,"currency":"EUR"}
                    """
                        .formatted(source.id())))
        .andExpect(status().isBadRequest())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("validation-failed"))
        .andExpect(jsonPath("$.errors[?(@.field == 'targetWalletId')]", hasSize(1)))
        .andExpect(jsonPath("$.errors[?(@.field == 'amount')]", hasSize(2)));
  }

  @Test
  void transferBetweenDifferentCurrenciesIsRejected() throws Exception {
    Wallet usdWallet = fixtures.wallet(fixtures.customer(), CurrencyCode.USD);

    postTransfer(aliceToken, newKey(), source.id(), usdWallet.id(), "10.00")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("currency-mismatch"));
    assertThat(fixtures.balance(source)).isEqualByComparingTo("100.00");
  }

  private int transferCount(String idempotencyKey) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM transfer WHERE idempotency_key = ?", Integer.class, idempotencyKey);
  }

  private int ledgerEntryCount(UUID transferId) {
    return jdbc.queryForObject(
        """
        SELECT count(*) FROM ledger_entry e
        JOIN ledger_transaction t ON t.id = e.transaction_id
        WHERE t.reference_id = ?
        """,
        Integer.class,
        transferId);
  }
}
