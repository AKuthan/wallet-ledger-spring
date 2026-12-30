package io.github.akuthan.walletledger.domain.event;

import io.github.akuthan.walletledger.domain.model.Money;
import java.time.Instant;
import java.util.UUID;

public record WithdrawalCompleted(
    UUID eventId, UUID withdrawalId, UUID walletId, Money amount, Instant occurredAt)
    implements DomainEvent {

  @Override
  public UUID aggregateId() {
    return withdrawalId;
  }

  @Override
  public String aggregateType() {
    return "Withdrawal";
  }
}
