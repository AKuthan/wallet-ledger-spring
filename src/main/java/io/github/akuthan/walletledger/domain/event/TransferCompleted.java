package io.github.akuthan.walletledger.domain.event;

import io.github.akuthan.walletledger.domain.model.Money;
import java.time.Instant;
import java.util.UUID;

public record TransferCompleted(
    UUID eventId,
    UUID transferId,
    UUID sourceWalletId,
    UUID targetWalletId,
    Money amount,
    Instant occurredAt)
    implements DomainEvent {

  @Override
  public UUID aggregateId() {
    return transferId;
  }

  @Override
  public String aggregateType() {
    return "Transfer";
  }
}
