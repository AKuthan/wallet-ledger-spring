package io.github.akuthan.walletledger.application.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReconciliationReport(
    Instant checkedAt, List<UUID> unbalancedTransactions, List<BalanceMismatch> balanceMismatches) {

  public ReconciliationReport {
    unbalancedTransactions = List.copyOf(unbalancedTransactions);
    balanceMismatches = List.copyOf(balanceMismatches);
  }

  public boolean isClean() {
    return unbalancedTransactions.isEmpty() && balanceMismatches.isEmpty();
  }

  public int mismatchCount() {
    return unbalancedTransactions.size() + balanceMismatches.size();
  }
}
