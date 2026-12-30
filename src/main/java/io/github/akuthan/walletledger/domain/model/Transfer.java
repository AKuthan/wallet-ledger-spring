package io.github.akuthan.walletledger.domain.model;

import io.github.akuthan.walletledger.domain.exception.DomainException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A movement of money between two wallets. Immutable; state transitions return a new instance and
 * reject illegal moves (PENDING -> COMPLETED | FAILED, COMPLETED -> REVERSED).
 */
public record Transfer(
    UUID id,
    UUID initiatorCustomerId,
    UUID sourceWalletId,
    UUID targetWalletId,
    Money amount,
    String idempotencyKey,
    TransferState state,
    Instant createdAt) {

  public Transfer {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(initiatorCustomerId, "initiatorCustomerId");
    Objects.requireNonNull(sourceWalletId, "sourceWalletId");
    Objects.requireNonNull(targetWalletId, "targetWalletId");
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(idempotencyKey, "idempotencyKey");
    Objects.requireNonNull(state, "state");
    Objects.requireNonNull(createdAt, "createdAt");
    if (amount.signum() <= 0) {
      throw new DomainException.InvalidMoney("Transfer amount must be positive: " + amount);
    }
    if (sourceWalletId.equals(targetWalletId)) {
      throw new DomainException.InvalidMoney("Source and target wallet must differ");
    }
  }

  public static Transfer initiate(
      UUID id,
      UUID initiatorCustomerId,
      UUID sourceWalletId,
      UUID targetWalletId,
      Money amount,
      String idempotencyKey,
      Instant now) {
    return new Transfer(
        id,
        initiatorCustomerId,
        sourceWalletId,
        targetWalletId,
        amount,
        idempotencyKey,
        new TransferState.Pending(),
        now);
  }

  public TransferStatus status() {
    return state.status();
  }

  public Transfer complete(Instant now) {
    if (!(state instanceof TransferState.Pending)) {
      throw new DomainException.IllegalTransferState(id, status(), "completed");
    }
    return withState(new TransferState.Completed(now));
  }

  public Transfer fail(TransferFailureReason reason) {
    if (!(state instanceof TransferState.Pending)) {
      throw new DomainException.IllegalTransferState(id, status(), "failed");
    }
    return withState(new TransferState.Failed(reason));
  }

  public Transfer reverse(Instant now) {
    if (!(state instanceof TransferState.Completed completed)) {
      throw new DomainException.IllegalTransferState(id, status(), "reversed");
    }
    return withState(new TransferState.Reversed(completed.completedAt(), now));
  }

  private Transfer withState(TransferState newState) {
    return new Transfer(
        id,
        initiatorCustomerId,
        sourceWalletId,
        targetWalletId,
        amount,
        idempotencyKey,
        newState,
        createdAt);
  }
}
