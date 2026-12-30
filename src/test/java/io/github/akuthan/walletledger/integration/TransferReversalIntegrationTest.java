package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.akuthan.walletledger.application.port.in.CashMovementUseCase;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

class TransferReversalIntegrationTest extends AbstractIntegrationTest {

  @Autowired private CashMovementUseCase cashMovements;

  private Customer alice;
  private Customer bob;
  private Wallet source;
  private Wallet target;
  private UUID transferId;

  @BeforeEach
  void setUp() throws Exception {
    alice = fixtures.customer();
    bob = fixtures.customer();
    source = fixtures.fundedWallet(alice, "100.00", CurrencyCode.EUR);
    target = fixtures.wallet(bob, CurrencyCode.EUR);
    String body =
        postTransfer(fixtures.tokenFor(alice), newKey(), source.id(), target.id(), "40.00")
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    transferId = UUID.fromString(JsonPath.read(body, "$.id"));
  }

  @Test
  void reversalWritesCompensatingEntriesAndRestoresBalances() throws Exception {
    List<Map<String, Object>> before = ledgerEntries();

    reverse(fixtures.adminToken())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REVERSED"))
        .andExpect(jsonPath("$.completedAt", notNullValue()))
        .andExpect(jsonPath("$.reversedAt", notNullValue()));

    assertThat(fixtures.balance(source)).isEqualByComparingTo("100.00");
    assertThat(fixtures.balance(target)).isEqualByComparingTo("0.00");

    List<Map<String, Object>> after = ledgerEntries();
    // The two original entries are still there, byte for byte, followed by two new ones.
    assertThat(after).hasSize(4);
    assertThat(after.subList(0, 2)).isEqualTo(before);
    assertThat(after.subList(2, 4))
        .extracting(
            row -> row.get("type") + ":" + row.get("account_id") + ":" + row.get("direction"))
        .containsExactlyInAnyOrder(
            "REVERSAL:" + source.ledgerAccountId() + ":CREDIT",
            "REVERSAL:" + target.ledgerAccountId() + ":DEBIT");
  }

  @Test
  void aTransferCanOnlyBeReversedOnce() throws Exception {
    reverse(fixtures.adminToken()).andExpect(status().isOk());

    reverse(fixtures.adminToken())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("illegal-transfer-state"));
    assertThat(fixtures.balance(source)).isEqualByComparingTo("100.00");
    assertThat(ledgerEntries()).hasSize(4);
  }

  @Test
  void customersCannotReverseTransfers() throws Exception {
    reverse(fixtures.tokenFor(alice)).andExpect(status().isForbidden());

    assertThat(fixtures.balance(source)).isEqualByComparingTo("60.00");
  }

  @Test
  void reversalFailsWhenTheRecipientHasAlreadySpentTheMoney() throws Exception {
    cashMovements.withdraw(
        Actor.customer(bob.id()), target.id(), Money.of("30.00", CurrencyCode.EUR));

    reverse(fixtures.adminToken())
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("insufficient-funds"));
    assertThat(fixtures.balance(source)).isEqualByComparingTo("60.00");
    assertThat(fixtures.balance(target)).isEqualByComparingTo("10.00");
  }

  private org.springframework.test.web.servlet.ResultActions reverse(String token)
      throws Exception {
    return mvc.perform(
        post("/api/v1/transfers/{id}/reversal", transferId)
            .header(HttpHeaders.AUTHORIZATION, token));
  }

  private List<Map<String, Object>> ledgerEntries() {
    return jdbc.queryForList(
        """
        SELECT e.seq, e.entry_id, t.type, e.account_id, e.direction, e.amount, e.created_at
        FROM ledger_entry e
        JOIN ledger_transaction t ON t.id = e.transaction_id
        WHERE t.reference_id = ?
        ORDER BY e.seq
        """,
        transferId);
  }
}
