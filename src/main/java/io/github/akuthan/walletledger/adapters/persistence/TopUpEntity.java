package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.TopUp;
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
@Table(name = "top_up")
class TopUpEntity {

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

  protected TopUpEntity() {}

  static TopUpEntity from(TopUp topUp) {
    TopUpEntity entity = new TopUpEntity();
    entity.id = topUp.id();
    entity.walletId = topUp.walletId();
    entity.amount = topUp.amount().amount();
    entity.currency = topUp.amount().currency();
    entity.createdAt = topUp.createdAt();
    return entity;
  }
}
