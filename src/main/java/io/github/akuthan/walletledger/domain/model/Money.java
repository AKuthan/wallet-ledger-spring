package io.github.akuthan.walletledger.domain.model;

import io.github.akuthan.walletledger.domain.exception.DomainException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * An amount in a specific currency. The amount is always stored with exactly the currency's scale,
 * so two equal amounts are also {@code equals}. Amounts with more fraction digits than the currency
 * allows are rejected rather than rounded.
 */
public record Money(BigDecimal amount, CurrencyCode currency) implements Comparable<Money> {

  public Money {
    Objects.requireNonNull(amount, "amount");
    Objects.requireNonNull(currency, "currency");
    if (amount.stripTrailingZeros().scale() > currency.fractionDigits()) {
      throw new DomainException.InvalidMoney(
          "Amount %s has more than %d fraction digits allowed for %s"
              .formatted(amount.toPlainString(), currency.fractionDigits(), currency));
    }
    amount = amount.setScale(currency.fractionDigits(), RoundingMode.UNNECESSARY);
  }

  public static Money of(String amount, CurrencyCode currency) {
    return new Money(new BigDecimal(amount), currency);
  }

  public static Money zero(CurrencyCode currency) {
    return new Money(BigDecimal.ZERO, currency);
  }

  public Money plus(Money other) {
    requireSameCurrency(other);
    return new Money(amount.add(other.amount), currency);
  }

  public Money minus(Money other) {
    requireSameCurrency(other);
    return new Money(amount.subtract(other.amount), currency);
  }

  /** Returns -1, 0 or 1 as this amount is negative, zero or positive. */
  public int signum() {
    return amount.signum();
  }

  public boolean isGreaterThan(Money other) {
    return compareTo(other) > 0;
  }

  @Override
  public int compareTo(Money other) {
    requireSameCurrency(other);
    return amount.compareTo(other.amount);
  }

  private void requireSameCurrency(Money other) {
    if (currency != other.currency) {
      throw new DomainException.CurrencyMismatch(currency, other.currency);
    }
  }

  @Override
  public String toString() {
    return amount.toPlainString() + " " + currency;
  }
}
