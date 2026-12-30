package io.github.akuthan.walletledger.domain.model;

import io.github.akuthan.walletledger.domain.exception.DomainException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * A balanced set of ledger entries. It is impossible to construct an instance whose debits do not
 * equal its credits, which is how the double-entry rule is enforced in the domain.
 */
public record LedgerTransaction(
    UUID id, Type type, UUID referenceId, List<LedgerEntry> entries, Instant createdAt) {

  public enum Type {
    TOP_UP,
    WITHDRAWAL,
    TRANSFER,
    REVERSAL
  }

  public LedgerTransaction {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(referenceId, "referenceId");
    Objects.requireNonNull(createdAt, "createdAt");
    entries = List.copyOf(entries);
    if (entries.size() < 2) {
      throw new DomainException.UnbalancedTransaction(
          "A ledger transaction needs at least two entries");
    }
    CurrencyCode currency = entries.getFirst().amount().currency();
    for (LedgerEntry entry : entries) {
      if (!entry.transactionId().equals(id)) {
        throw new DomainException.UnbalancedTransaction(
            "Entry %s belongs to another transaction".formatted(entry.id()));
      }
      if (entry.amount().currency() != currency) {
        throw new DomainException.CurrencyMismatch(currency, entry.amount().currency());
      }
    }
    BigDecimal debits = total(entries, EntryDirection.DEBIT);
    BigDecimal credits = total(entries, EntryDirection.CREDIT);
    if (debits.compareTo(credits) != 0) {
      throw new DomainException.UnbalancedTransaction(
          "Debits (%s) do not equal credits (%s)".formatted(debits, credits));
    }
  }

  /** Creates a new balanced transaction from the given postings. */
  public static LedgerTransaction post(
      Type type, UUID referenceId, Instant now, List<Posting> postings) {
    UUID id = UUID.randomUUID();
    List<LedgerEntry> entries =
        postings.stream()
            .map(
                p ->
                    new LedgerEntry(
                        UUID.randomUUID(), id, p.accountId(), p.direction(), p.amount(), now))
            .toList();
    return new LedgerTransaction(id, type, referenceId, entries, now);
  }

  /**
   * Builds the compensating transaction for this one: the same accounts and amounts with every
   * direction flipped. The original entries are left untouched.
   */
  public LedgerTransaction reversal(Instant now) {
    List<Posting> compensating =
        entries.stream()
            .map(e -> new Posting(e.accountId(), e.direction().opposite(), e.amount()))
            .toList();
    return post(Type.REVERSAL, referenceId, now, compensating);
  }

  public BigDecimal totalDebits() {
    return total(entries, EntryDirection.DEBIT);
  }

  public BigDecimal totalCredits() {
    return total(entries, EntryDirection.CREDIT);
  }

  private static BigDecimal total(List<LedgerEntry> entries, EntryDirection direction) {
    return entries.stream()
        .filter(e -> e.direction() == direction)
        .map(e -> e.amount().amount())
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }
}
