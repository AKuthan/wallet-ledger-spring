package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** A customer may only see and move money from their own wallets. */
class AccessControlIntegrationTest extends AbstractIntegrationTest {

  private Customer alice;
  private Wallet aliceWallet;
  private Wallet malloryWallet;
  private String aliceToken;
  private String malloryToken;

  @BeforeEach
  void setUp() {
    alice = fixtures.customer();
    Customer mallory = fixtures.customer();
    aliceWallet = fixtures.fundedWallet(alice, "100.00", CurrencyCode.EUR);
    malloryWallet = fixtures.wallet(mallory, CurrencyCode.EUR);
    aliceToken = fixtures.tokenFor(alice);
    malloryToken = fixtures.tokenFor(mallory);
  }

  @Test
  void ownerCanReadTheirWallet() throws Exception {
    mvc.perform(
            get("/api/v1/wallets/{id}", aliceWallet.id())
                .header(HttpHeaders.AUTHORIZATION, aliceToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.balance").value(100.00));
  }

  @Test
  void anotherCustomerCannotReadTheWalletOrItsHistory() throws Exception {
    mvc.perform(
            get("/api/v1/wallets/{id}", aliceWallet.id())
                .header(HttpHeaders.AUTHORIZATION, malloryToken))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("forbidden"));

    mvc.perform(
            get("/api/v1/wallets/{id}/transactions", aliceWallet.id())
                .header(HttpHeaders.AUTHORIZATION, malloryToken))
        .andExpect(status().isForbidden());

    mvc.perform(
            get("/api/v1/customers/{id}/wallets", alice.id())
                .header(HttpHeaders.AUTHORIZATION, malloryToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void anotherCustomerCannotMoveMoneyOutOfTheWallet() throws Exception {
    postTransfer(malloryToken, newKey(), aliceWallet.id(), malloryWallet.id(), "50.00")
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("forbidden"));

    mvc.perform(
            post("/api/v1/withdrawals")
                .header(HttpHeaders.AUTHORIZATION, malloryToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"walletId":"%s","amount":50.00,"currency":"EUR"}
                    """
                        .formatted(aliceWallet.id())))
        .andExpect(status().isForbidden());

    assertThat(fixtures.balance(aliceWallet)).isEqualByComparingTo("100.00");
    assertThat(fixtures.balance(malloryWallet)).isEqualByComparingTo("0.00");
  }

  @Test
  void customersCannotUseAdminEndpoints() throws Exception {
    mvc.perform(
            post("/api/v1/customers")
                .header(HttpHeaders.AUTHORIZATION, aliceToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"fullName":"Someone Else","email":"someone@example.test"}
                    """))
        .andExpect(status().isForbidden())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

    mvc.perform(post("/api/v1/admin/reconciliation").header(HttpHeaders.AUTHORIZATION, aliceToken))
        .andExpect(status().isForbidden());
  }

  @Test
  void adminCanReadAnyWallet() throws Exception {
    mvc.perform(
            get("/api/v1/wallets/{id}", aliceWallet.id())
                .header(HttpHeaders.AUTHORIZATION, fixtures.adminToken()))
        .andExpect(status().isOk());
  }

  @Test
  void requestsWithoutAValidTokenAreUnauthorized() throws Exception {
    mvc.perform(get("/api/v1/wallets/{id}", aliceWallet.id()))
        .andExpect(status().isUnauthorized())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
        .andExpect(jsonPath("$.code").value("unauthorized"));

    mvc.perform(
            get("/api/v1/wallets/{id}", aliceWallet.id())
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void devTokenEndpointIssuesUsableTokens() throws Exception {
    String body =
        mvc.perform(
                post("/dev/token")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        """
                        {"subject":"%s","roles":["CUSTOMER"]}
                        """
                            .formatted(alice.id())))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String token = com.jayway.jsonpath.JsonPath.read(body, "$.accessToken");

    mvc.perform(
            get("/api/v1/customers/{id}", alice.id())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(alice.id().toString()));
  }
}
