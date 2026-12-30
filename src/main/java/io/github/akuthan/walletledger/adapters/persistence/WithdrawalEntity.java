package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Withdrawal;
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
@Table(name = "withdrawal")
class WithdrawalEntity {

  @Id private UUID id;

  @Column(name = "wallet_id", nullable = false)
  private UUID walletId;

  @Column(nullable = false, precision = 19, scale = 2)
  private BigDecimal amount;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 3)
  private CurrencyCode currency;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected WithdrawalEntity() {}

  static WithdrawalEntity from(Withdrawal withdrawal) {
    WithdrawalEntity entity = new WithdrawalEntity();
    entity.id = withdrawal.id();
    entity.walletId = withdrawal.walletId();
    entity.amount = withdrawal.amount().amount();
    entity.currency = withdrawal.amount().currency();
    entity.createdAt = withdrawal.createdAt();
    return entity;
  }
}
