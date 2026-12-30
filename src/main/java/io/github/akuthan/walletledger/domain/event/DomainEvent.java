package io.github.akuthan.walletledger.domain.event;

import java.time.Instant;
import java.util.UUID;

/** Something that happened in the ledger and is worth telling other systems about. */
public sealed interface DomainEvent
    permits TransferCompleted, TransferReversed, TopUpCompleted, WithdrawalCompleted {

  /** Unique per event; consumers use it to detect duplicate deliveries. */
  UUID eventId();

  Instant occurredAt();

  UUID aggregateId();

  String aggregateType();

  default String eventType() {
    return getClass().getSimpleName();
  }
}
