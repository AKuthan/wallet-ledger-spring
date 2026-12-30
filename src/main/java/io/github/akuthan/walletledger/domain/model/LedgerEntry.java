package io.github.akuthan.walletledger.domain.model;

import io.github.akuthan.walletledger.domain.exception.DomainException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** One immutable debit or credit line of a {@link LedgerTransaction}. */
public record LedgerEntry(
    UUID id,
    UUID transactionId,
    UUID accountId,
    EntryDirection direction,
    Money amount,
    Instant createdAt) {

  public LedgerEntry {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(transactionId, "transactionId");
    Objects.requireNonNull(accountId, "accountId");
    Objects.requireNonNull(direction, "direction");
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(createdAt, "createdAt");
    if (amount.signum() <= 0) {
      throw new DomainException.InvalidMoney("Ledger entry amount must be positive: " + amount);
    }
  }
}
