package io.github.akuthan.walletledger.domain.exception;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.TransferStatus;
import java.util.UUID;

/**
 * Closed hierarchy of business-rule violations. Being sealed lets callers (for example the HTTP
 * error mapper) switch over every case exhaustively.
 */
public abstract sealed class DomainException extends RuntimeException {

  protected DomainException(String message) {
    super(message);
  }

  public static final class InvalidMoney extends DomainException {
    public InvalidMoney(String message) {
      super(message);
    }
  }

  public static final class CurrencyMismatch extends DomainException {
    public CurrencyMismatch(CurrencyCode expected, CurrencyCode actual) {
      super("Currency mismatch: expected %s but got %s".formatted(expected, actual));
    }
  }

  public static final class InsufficientFunds extends DomainException {
    public InsufficientFunds(UUID walletId, Money requested) {
      super("Wallet %s has insufficient funds for %s".formatted(walletId, requested));
    }
  }

  public static final class UnbalancedTransaction extends DomainException {
    public UnbalancedTransaction(String message) {
      super(message);
    }
  }

  public static final class IllegalTransferState extends DomainException {
    public IllegalTransferState(UUID transferId, TransferStatus current, String attempted) {
      super("Transfer %s is %s and cannot be %s".formatted(transferId, current, attempted));
    }
  }
}
