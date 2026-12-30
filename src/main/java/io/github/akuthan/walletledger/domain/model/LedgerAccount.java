package io.github.akuthan.walletledger.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * An account in the ledger. Wallet accounts hold customer money; the per-currency settlement
 * account is the counterparty for money entering or leaving the platform.
 */
public record LedgerAccount(UUID id, Type type, CurrencyCode currency, Instant createdAt) {

  public enum Type {
    WALLET,
    SETTLEMENT
  }

  public LedgerAccount {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(currency, "currency");
    Objects.requireNonNull(createdAt, "createdAt");
  }

  public static LedgerAccount forWallet(UUID id, CurrencyCode currency, Instant now) {
    return new LedgerAccount(id, Type.WALLET, currency, now);
  }
}
