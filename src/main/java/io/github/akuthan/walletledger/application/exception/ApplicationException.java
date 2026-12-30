package io.github.akuthan.walletledger.application.exception;

import io.github.akuthan.walletledger.domain.model.TransferFailureReason;
import java.util.UUID;

/** Closed hierarchy of use-case level failures (as opposed to domain rule violations). */
public abstract sealed class ApplicationException extends RuntimeException {

  protected ApplicationException(String message) {
    super(message);
  }

  public static final class NotFound extends ApplicationException {
    public NotFound(String resource, Object id) {
      super("%s %s was not found".formatted(resource, id));
    }
  }

  public static final class Forbidden extends ApplicationException {
    public Forbidden(String message) {
      super(message);
    }
  }

  public static final class Conflict extends ApplicationException {
    public Conflict(String message) {
      super(message);
    }
  }

  /** A request with the same idempotency key is still being processed. */
  public static final class RequestInProgress extends ApplicationException {
    public RequestInProgress(String idempotencyKey) {
      super("A request with idempotency key '%s' is still in progress".formatted(idempotencyKey));
    }
  }

  /** The idempotency key was already used for a request with a different payload. */
  public static final class IdempotencyKeyReuse extends ApplicationException {
    public IdempotencyKeyReuse(String idempotencyKey) {
      super(
          "Idempotency key '%s' was already used with a different request"
              .formatted(idempotencyKey));
    }
  }

  /** The transfer was recorded as FAILED because a business rule rejected it. */
  public static final class TransferRejected extends ApplicationException {
    private final UUID transferId;
    private final TransferFailureReason reason;

    public TransferRejected(UUID transferId, TransferFailureReason reason) {
      super("Transfer %s was rejected: %s".formatted(transferId, reason));
      this.transferId = transferId;
      this.reason = reason;
    }

    public UUID transferId() {
      return transferId;
    }

    public TransferFailureReason reason() {
      return reason;
    }
  }
}
