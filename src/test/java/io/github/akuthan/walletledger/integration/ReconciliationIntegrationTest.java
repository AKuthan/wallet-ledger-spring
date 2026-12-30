package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.akuthan.walletledger.application.model.BalanceMismatch;
import io.github.akuthan.walletledger.application.model.ReconciliationReport;
import io.github.akuthan.walletledger.application.port.in.ReconciliationUseCase;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

class ReconciliationIntegrationTest extends AbstractIntegrationTest {

  @Autowired private ReconciliationUseCase reconciliation;

  @Test
  void reportsAWalletWhoseStoredBalanceDriftedFromTheLedger() {
    Wallet wallet = fixtures.fundedWallet(fixtures.customer(), "100.00", CurrencyCode.EUR);
    assertThat(reconciliation.reconcile().balanceMismatches())
        .extracting(BalanceMismatch::walletId)
        .doesNotContain(wallet.id());

    // Simulate a bug or a manual data fix that bypassed the ledger.
    jdbc.update("UPDATE wallet SET balance = balance + 5 WHERE id = ?", wallet.id());
    try {
      ReconciliationReport report = reconciliation.reconcile();

      assertThat(report.isClean()).isFalse();
      assertThat(report.unbalancedTransactions()).isEmpty();
      assertThat(report.balanceMismatches())
          .filteredOn(m -> m.walletId().equals(wallet.id()))
          .singleElement()
          .satisfies(
              mismatch -> {
                assertThat(mismatch.storedBalance()).isEqualByComparingTo("105.00");
                assertThat(mismatch.ledgerBalance()).isEqualByComparingTo("100.00");
              });
    } finally {
      jdbc.update("UPDATE wallet SET balance = balance - 5 WHERE id = ?", wallet.id());
    }

    assertThat(reconciliation.reconcile().balanceMismatches())
        .extracting(BalanceMismatch::walletId)
        .doesNotContain(wallet.id());
  }

  @Test
  void adminCanTriggerReconciliationOverHttp() throws Exception {
    mvc.perform(
            post("/api/v1/admin/reconciliation")
                .header(HttpHeaders.AUTHORIZATION, fixtures.adminToken()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.checkedAt").exists())
        .andExpect(jsonPath("$.unbalancedTransactions").isEmpty());
  }
}
