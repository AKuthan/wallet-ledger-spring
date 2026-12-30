package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.akuthan.walletledger.application.port.in.CashMovementUseCase;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.transaction.support.TransactionTemplate;

/** The double-entry invariant and ledger immutability, checked against the real database. */
class LedgerIntegrityIntegrationTest extends AbstractIntegrationTest {

  @Autowired private CashMovementUseCase cashMovements;
  @Autowired private TransactionTemplate transactionTemplate;

  @Test
  void debitsEqualCreditsAfterEveryKindOfMovement() throws Exception {
    Customer alice = fixtures.customer();
    Customer bob = fixtures.customer();
    Wallet aliceWallet = fixtures.fundedWallet(alice, "500.00", CurrencyCode.TRY);
    Wallet bobWallet = fixtures.wallet(bob, CurrencyCode.TRY);

    String transfer =
        mvc.perform(
                post("/api/v1/transfers")
                    .header(HttpHeaders.AUTHORIZATION, fixtures.tokenFor(alice))
                    .header("Idempotency-Key", newKey())
                    .contentType("application/json")
                    .content(
                        """
                        {"sourceWalletId":"%s","targetWalletId":"%s","amount":120.50,"currency":"TRY"}
                        """
                            .formatted(aliceWallet.id(), bobWallet.id())))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    cashMovements.withdraw(
        Actor.customer(alice.id()), aliceWallet.id(), Money.of("20.50", CurrencyCode.TRY));
    mvc.perform(
            post("/api/v1/transfers/{id}/reversal", (String) JsonPath.read(transfer, "$.id"))
                .header(HttpHeaders.AUTHORIZATION, fixtures.adminToken()))
        .andExpect(status().isOk());

    // Across the whole ledger and within every single transaction.
    assertThat(
            jdbc.queryForObject(
                """
                SELECT COALESCE(SUM(CASE WHEN direction = 'DEBIT' THEN amount ELSE -amount END), 0)
                FROM ledger_entry
                """,
                BigDecimal.class))
        .isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(
            jdbc.queryForObject(
                """
                SELECT count(*) FROM (
                    SELECT transaction_id FROM ledger_entry GROUP BY transaction_id
                    HAVING SUM(CASE WHEN direction = 'DEBIT' THEN amount ELSE -amount END) <> 0
                ) unbalanced
                """,
                Integer.class))
        .isZero();
    // And each wallet's stored balance is what its ledger account says.
    assertThat(fixtures.balance(aliceWallet)).isEqualByComparingTo(ledgerBalance(aliceWallet));
    assertThat(fixtures.balance(bobWallet)).isEqualByComparingTo(ledgerBalance(bobWallet));
    assertThat(fixtures.balance(aliceWallet)).isEqualByComparingTo("479.50");
    assertThat(fixtures.balance(bobWallet)).isEqualByComparingTo("0.00");
  }

  @Test
  void ledgerEntriesCannotBeUpdatedOrDeleted() {
    Wallet wallet = fixtures.fundedWallet(fixtures.customer(), "10.00", CurrencyCode.USD);

    assertThatThrownBy(
            () ->
                jdbc.update(
                    "UPDATE ledger_entry SET amount = amount + 1 WHERE account_id = ?",
                    wallet.ledgerAccountId()))
        .isInstanceOf(DataAccessException.class)
        .hasStackTraceContaining("immutable");
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "DELETE FROM ledger_entry WHERE account_id = ?", wallet.ledgerAccountId()))
        .isInstanceOf(DataAccessException.class)
        .hasStackTraceContaining("immutable");
    assertThat(ledgerBalance(wallet)).isEqualByComparingTo("10.00");
  }

  @Test
  void theDatabaseRejectsAnUnbalancedLedgerTransaction() {
    Wallet wallet = fixtures.wallet(fixtures.customer(), CurrencyCode.USD);
    UUID transactionId = UUID.randomUUID();

    // A single credit with no matching debit: "money from nowhere".
    assertThatThrownBy(
            () ->
                transactionTemplate.executeWithoutResult(
                    tx -> {
                      jdbc.update(
                          """
                          INSERT INTO ledger_transaction (id, type, reference_id, created_at)
                          VALUES (?, 'TOP_UP', ?, now())
                          """,
                          transactionId,
                          UUID.randomUUID());
                      jdbc.update(
                          """
                          INSERT INTO ledger_entry
                              (entry_id, transaction_id, account_id, direction, amount, currency,
                               created_at)
                          VALUES (?, ?, ?, 'CREDIT', 100.00, 'USD', now())
                          """,
                          UUID.randomUUID(),
                          transactionId,
                          wallet.ledgerAccountId());
                    }))
        .hasStackTraceContaining("unbalanced");

    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM ledger_transaction WHERE id = ?",
                Integer.class,
                transactionId))
        .isZero();
  }

  @Test
  void theDatabaseRejectsANegativeWalletBalance() {
    Wallet wallet = fixtures.wallet(fixtures.customer(), CurrencyCode.USD);

    assertThatThrownBy(
            () -> jdbc.update("UPDATE wallet SET balance = -0.01 WHERE id = ?", wallet.id()))
        .isInstanceOf(DataAccessException.class);
  }

  private BigDecimal ledgerBalance(Wallet wallet) {
    return jdbc.queryForObject(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE -amount END), 0)
        FROM ledger_entry WHERE account_id = ?
        """,
        BigDecimal.class,
        wallet.ledgerAccountId());
  }
}
