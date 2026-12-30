package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.application.model.HistoryItem;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.LedgerAccount;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Append-only access to the ledger. There is deliberately no update or delete. */
public interface LedgerRepository {

  LedgerAccount saveAccount(LedgerAccount account);

  /** Id of the settlement account that is the counterparty for cash in/out in a currency. */
  UUID settlementAccountId(CurrencyCode currency);

  void append(LedgerTransaction transaction);

  Optional<LedgerTransaction> findByReference(LedgerTransaction.Type type, UUID referenceId);

  /** Entries of one account, newest first, strictly older than {@code beforeSequence}. */
  List<HistoryItem> history(UUID accountId, long beforeSequence, int limit);
}
