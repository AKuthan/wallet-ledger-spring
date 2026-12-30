package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.application.model.BalanceMismatch;
import java.util.List;
import java.util.UUID;

public interface ReconciliationQueries {

  /** Ledger transactions whose debits do not equal their credits. */
  List<UUID> findUnbalancedTransactionIds();

  /** Wallets whose stored balance differs from the balance derived from ledger entries. */
  List<BalanceMismatch> findBalanceMismatches();
}
