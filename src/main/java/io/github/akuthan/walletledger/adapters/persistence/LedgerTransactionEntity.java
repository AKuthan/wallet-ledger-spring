package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.LedgerEntry;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "ledger_transaction")
class LedgerTransactionEntity {

  @Id private UUID id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private LedgerTransaction.Type type;

  @Column(name = "reference_id", nullable = false)
  private UUID referenceId;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected LedgerTransactionEntity() {}

  static LedgerTransactionEntity from(LedgerTransaction transaction) {
    LedgerTransactionEntity entity = new LedgerTransactionEntity();
    entity.id = transaction.id();
    entity.type = transaction.type();
    entity.referenceId = transaction.referenceId();
    entity.createdAt = transaction.createdAt();
    return entity;
  }

  UUID id() {
    return id;
  }

  LedgerTransaction toDomain(List<LedgerEntry> entries) {
    return new LedgerTransaction(id, type, referenceId, entries, createdAt);
  }
}
