package io.github.akuthan.walletledger.domain.model;

import java.util.UUID;

/** A requested debit or credit, before it becomes a {@link LedgerEntry} of a transaction. */
public record Posting(UUID accountId, EntryDirection direction, Money amount) {

  public static Posting debit(UUID accountId, Money amount) {
    return new Posting(accountId, EntryDirection.DEBIT, amount);
  }

  public static Posting credit(UUID accountId, Money amount) {
    return new Posting(accountId, EntryDirection.CREDIT, amount);
  }
}
