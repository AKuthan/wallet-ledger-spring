package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Wallet;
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
@Table(name = "wallet")
class WalletEntity {

  @Id private UUID id;

  @Column(name = "customer_id", nullable = false)
  private UUID customerId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 3)
  private CurrencyCode currency;

  @Column(name = "ledger_account_id", nullable = false)
  private UUID ledgerAccountId;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal balance;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected WalletEntity() {}

  static WalletEntity from(Wallet wallet) {
    WalletEntity entity = new WalletEntity();
    entity.id = wallet.id();
    entity.customerId = wallet.customerId();
    entity.currency = wallet.currency();
    entity.ledgerAccountId = wallet.ledgerAccountId();
    entity.balance = wallet.balance().amount();
    entity.createdAt = wallet.createdAt();
    return entity;
  }

  Wallet toDomain() {
    return new Wallet(
        id, customerId, currency, ledgerAccountId, new Money(balance, currency), createdAt);
  }
}
