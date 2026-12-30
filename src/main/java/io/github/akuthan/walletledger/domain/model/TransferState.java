package io.github.akuthan.walletledger.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Lifecycle state of a transfer. Each state carries exactly the data that exists in that state, so
 * there are no nullable "completedAt"/"failureReason" fields to keep consistent by hand.
 */
public sealed interface TransferState {

  TransferStatus status();

  record Pending() implements TransferState {
    @Override
    public TransferStatus status() {
      return TransferStatus.PENDING;
    }
  }

  record Completed(Instant completedAt) implements TransferState {
    public Completed {
      Objects.requireNonNull(completedAt, "completedAt");
    }

    @Override
    public TransferStatus status() {
      return TransferStatus.COMPLETED;
    }
  }

  record Failed(TransferFailureReason reason) implements TransferState {
    public Failed {
      Objects.requireNonNull(reason, "reason");
    }

    @Override
    public TransferStatus status() {
      return TransferStatus.FAILED;
    }
  }

  record Reversed(Instant completedAt, Instant reversedAt) implements TransferState {
    public Reversed {
      Objects.requireNonNull(completedAt, "completedAt");
      Objects.requireNonNull(reversedAt, "reversedAt");
    }

    @Override
    public TransferStatus status() {
      return TransferStatus.REVERSED;
    }
  }
}
