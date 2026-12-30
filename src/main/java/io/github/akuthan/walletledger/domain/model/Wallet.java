package io.github.akuthan.walletledger.domain.model;

import io.github.akuthan.walletledger.domain.exception.DomainException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A customer's wallet in one currency. Immutable: {@link #credit} and {@link #debit} return a new
 * instance. The balance mirrors the wallet's ledger account and can never be negative.
 */
public record Wallet(
    UUID id,
    UUID customerId,
    CurrencyCode currency,
    UUID ledgerAccountId,
    Money balance,
    Instant createdAt) {

  public Wallet {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(customerId, "customerId");
    Objects.requireNonNull(currency, "currency");
    Objects.requireNonNull(ledgerAccountId, "ledgerAccountId");
    Objects.requireNonNull(balance, "balance");
    Objects.requireNonNull(createdAt, "createdAt");
    if (balance.currency() != currency) {
      throw new DomainException.CurrencyMismatch(currency, balance.currency());
    }
    if (balance.signum() < 0) {
      throw new DomainException.InsufficientFunds(id, balance);
    }
  }

  public static Wallet open(
      UUID id, UUID customerId, CurrencyCode currency, UUID ledgerAccountId, Instant now) {
    return new Wallet(id, customerId, currency, ledgerAccountId, Money.zero(currency), now);
  }

  public boolean canDebit(Money amount) {
    return !amount.isGreaterThan(balance);
  }

  public Wallet credit(Money amount) {
    requirePositive(amount);
    return withBalance(balance.plus(amount));
  }

  public Wallet debit(Money amount) {
    requirePositive(amount);
    if (!canDebit(amount)) {
      throw new DomainException.InsufficientFunds(id, amount);
    }
    return withBalance(balance.minus(amount));
  }

  private Wallet withBalance(Money newBalance) {
    return new Wallet(id, customerId, currency, ledgerAccountId, newBalance, createdAt);
  }

  private void requirePositive(Money amount) {
    if (amount.currency() != currency) {
      throw new DomainException.CurrencyMismatch(currency, amount.currency());
    }
    if (amount.signum() <= 0) {
      throw new DomainException.InvalidMoney("Amount must be positive but was " + amount);
    }
  }
}
