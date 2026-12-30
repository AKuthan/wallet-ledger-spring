package io.github.akuthan.walletledger.domain.event;

import io.github.akuthan.walletledger.domain.model.Money;
import java.time.Instant;
import java.util.UUID;

public record TopUpCompleted(
    UUID eventId, UUID topUpId, UUID walletId, Money amount, Instant occurredAt)
    implements DomainEvent {

  @Override
  public UUID aggregateId() {
    return topUpId;
  }

  @Override
  public String aggregateType() {
    return "TopUp";
  }
}
