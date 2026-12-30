package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.application.model.HistoryItem;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.EntryDirection;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import io.github.akuthan.walletledger.domain.model.Money;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** JPQL projection of a ledger entry joined with its transaction. */
record HistoryRow(
    Long seq,
    UUID entryId,
    UUID transactionId,
    LedgerTransaction.Type type,
    UUID referenceId,
    EntryDirection direction,
    BigDecimal amount,
    CurrencyCode currency,
    Instant createdAt) {

  HistoryItem toDomain() {
    return new HistoryItem(
        seq,
        entryId,
        transactionId,
        type,
        referenceId,
        direction,
        new Money(amount, currency),
        createdAt);
  }
}
