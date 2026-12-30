package io.github.akuthan.walletledger.application.model;

import io.github.akuthan.walletledger.domain.model.EntryDirection;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import io.github.akuthan.walletledger.domain.model.Money;
import java.time.Instant;
import java.util.UUID;

/** One line of a wallet's transaction history, backed by a ledger entry. */
public record HistoryItem(
    long sequence,
    UUID entryId,
    UUID transactionId,
    LedgerTransaction.Type type,
    UUID referenceId,
    EntryDirection direction,
    Money amount,
    Instant createdAt) {}
