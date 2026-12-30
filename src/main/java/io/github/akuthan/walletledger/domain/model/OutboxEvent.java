package io.github.akuthan.walletledger.domain.model;

import java.time.Instant;
import java.util.UUID;

/** A serialized domain event waiting in the transactional outbox to be relayed to the broker. */
public record OutboxEvent(
    UUID id,
    String aggregateType,
    UUID aggregateId,
    String eventType,
    String payload,
    Instant createdAt) {}
