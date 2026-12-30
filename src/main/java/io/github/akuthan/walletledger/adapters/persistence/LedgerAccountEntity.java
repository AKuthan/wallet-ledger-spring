package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.LedgerAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "ledger_account")
class LedgerAccountEntity {

  @Id private UUID id;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private LedgerAccount.Type type;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 3)
  private CurrencyCode currency;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected LedgerAccountEntity() {}

  static LedgerAccountEntity from(LedgerAccount account) {
    LedgerAccountEntity entity = new LedgerAccountEntity();
    entity.id = account.id();
    entity.type = account.type();
    entity.currency = account.currency();
    entity.createdAt = account.createdAt();
    return entity;
  }

  LedgerAccount toDomain() {
    return new LedgerAccount(id, type, currency, createdAt);
  }
}
