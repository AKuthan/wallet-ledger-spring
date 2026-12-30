package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Transfer;
import io.github.akuthan.walletledger.domain.model.TransferFailureReason;
import io.github.akuthan.walletledger.domain.model.TransferState;
import io.github.akuthan.walletledger.domain.model.TransferStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transfer")
class TransferEntity {

  @Id private UUID id;

  @Column(name = "initiator_customer_id", nullable = false)
  private UUID initiatorCustomerId;

  @Column(name = "source_wallet_id", nullable = false)
  private UUID sourceWalletId;

  @Column(name = "target_wallet_id", nullable = false)
  private UUID targetWalletId;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 3)
  private CurrencyCode currency;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private TransferStatus status;

  @Enumerated(EnumType.STRING)
  @Column(name = "failure_reason", length = 40)
  private TransferFailureReason failureReason;

  @Column(name = "idempotency_key", nullable = false, length = 100)
  private String idempotencyKey;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "completed_at")
  private Instant completedAt;

  @Column(name = "reversed_at")
  private Instant reversedAt;

  protected TransferEntity() {}

  static TransferEntity from(Transfer transfer) {
    TransferEntity entity = new TransferEntity();
    entity.id = transfer.id();
    entity.initiatorCustomerId = transfer.initiatorCustomerId();
    entity.sourceWalletId = transfer.sourceWalletId();
    entity.targetWalletId = transfer.targetWalletId();
    entity.amount = transfer.amount().amount();
    entity.currency = transfer.amount().currency();
    entity.idempotencyKey = transfer.idempotencyKey();
    entity.createdAt = transfer.createdAt();
    entity.status = transfer.status();
    switch (transfer.state()) {
      case TransferState.Pending pending -> {}
      case TransferState.Completed completed -> entity.completedAt = completed.completedAt();
      case TransferState.Failed failed -> entity.failureReason = failed.reason();
      case TransferState.Reversed reversed -> {
        entity.completedAt = reversed.completedAt();
        entity.reversedAt = reversed.reversedAt();
      }
    }
    return entity;
  }

  Transfer toDomain() {
    TransferState state =
        switch (status) {
          case PENDING -> new TransferState.Pending();
          case COMPLETED -> new TransferState.Completed(completedAt);
          case FAILED -> new TransferState.Failed(failureReason);
          case REVERSED -> new TransferState.Reversed(completedAt, reversedAt);
        };
    return new Transfer(
        id,
        initiatorCustomerId,
        sourceWalletId,
        targetWalletId,
        new Money(amount, currency),
        idempotencyKey,
        state,
        createdAt);
  }
}
