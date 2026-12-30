package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.EntryDirection;
import io.github.akuthan.walletledger.domain.model.LedgerEntry;
import io.github.akuthan.walletledger.domain.model.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Append-only ledger line. {@code seq} is a database-generated, monotonically increasing number
 * used as the cursor for transaction history.
 */
@Entity
@Immutable
@Table(name = "ledger_entry")
class LedgerEntryEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long seq;

  @Column(name = "entry_id", nullable = false)
  private UUID entryId;

  @Column(name = "transaction_id", nullable = false)
  private UUID transactionId;

  @Column(name = "account_id", nullable = false)
  private UUID accountId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 6)
  private EntryDirection direction;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 3)
  private CurrencyCode currency;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected LedgerEntryEntity() {}

  static LedgerEntryEntity from(LedgerEntry entry) {
    LedgerEntryEntity entity = new LedgerEntryEntity();
    entity.entryId = entry.id();
    entity.transactionId = entry.transactionId();
    entity.accountId = entry.accountId();
    entity.direction = entry.direction();
    entity.amount = entry.amount().amount();
    entity.currency = entry.amount().currency();
    entity.createdAt = entry.createdAt();
    return entity;
  }

  LedgerEntry toDomain() {
    return new LedgerEntry(
        entryId, transactionId, accountId, direction, new Money(amount, currency), createdAt);
  }
}
