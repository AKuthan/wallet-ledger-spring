package io.github.akuthan.walletledger.domain.model;

/** Supported ISO 4217 currencies together with their minor-unit scale. */
public enum CurrencyCode {
  TRY(2),
  EUR(2),
  USD(2);

  private final int fractionDigits;

  CurrencyCode(int fractionDigits) {
    this.fractionDigits = fractionDigits;
  }

  public int fractionDigits() {
    return fractionDigits;
  }
}
