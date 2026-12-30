package io.github.akuthan.walletledger.application.service;

import io.github.akuthan.walletledger.application.model.ReconciliationReport;
import io.github.akuthan.walletledger.application.port.in.ReconciliationUseCase;
import io.github.akuthan.walletledger.application.port.out.ReconciliationQueries;
import io.github.akuthan.walletledger.application.port.out.WalletMetrics;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifies the two ledger invariants after the fact: every ledger transaction balances, and every
 * stored wallet balance equals the balance derived from its ledger entries.
 */
@Service
public class ReconciliationService implements ReconciliationUseCase {

  private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);

  private final ReconciliationQueries queries;
  private final WalletMetrics metrics;
  private final Clock clock;

  public ReconciliationService(ReconciliationQueries queries, WalletMetrics metrics, Clock clock) {
    this.queries = queries;
    this.metrics = metrics;
    this.clock = clock;
  }

  @Override
  @Transactional(readOnly = true)
  public ReconciliationReport reconcile() {
    ReconciliationReport report =
        new ReconciliationReport(
            clock.instant(),
            queries.findUnbalancedTransactionIds(),
            queries.findBalanceMismatches());

    metrics.reconciliationFinished(report.mismatchCount());
    if (report.isClean()) {
      log.info("Reconciliation finished: ledger is consistent");
    } else {
      report
          .unbalancedTransactions()
          .forEach(id -> log.error("Reconciliation: ledger transaction {} is unbalanced", id));
      report
          .balanceMismatches()
          .forEach(
              m ->
                  log.error(
                      "Reconciliation: wallet {} stores balance {} but its ledger says {}",
                      m.walletId(),
                      m.storedBalance(),
                      m.ledgerBalance()));
    }
    return report;
  }
}
