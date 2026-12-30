package io.github.akuthan.walletledger.adapters.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.akuthan.walletledger.application.port.out.DomainEventPublisher;
import io.github.akuthan.walletledger.application.port.out.OutboxRepository;
import io.github.akuthan.walletledger.domain.event.DomainEvent;
import io.github.akuthan.walletledger.domain.model.OutboxEvent;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The write side of the transactional outbox. Publishing an event only inserts a row; it requires
 * an existing transaction so the event can never be stored without the business change (or the
 * other way round).
 */
@Repository
class OutboxPersistenceAdapter implements DomainEventPublisher, OutboxRepository {

  private final JpaRepositories.Outbox outbox;
  private final ObjectMapper objectMapper;

  OutboxPersistenceAdapter(JpaRepositories.Outbox outbox, ObjectMapper objectMapper) {
    this.outbox = outbox;
    this.objectMapper = objectMapper;
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void publish(DomainEvent event) {
    OutboxEvent row =
        new OutboxEvent(
            event.eventId(),
            event.aggregateType(),
            event.aggregateId(),
            event.eventType(),
            serialize(event),
            event.occurredAt());
    outbox.save(OutboxEventEntity.from(row));
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public List<OutboxEvent> lockUnpublishedBatch(int batchSize) {
    return outbox.lockUnpublishedBatch(batchSize).stream()
        .map(OutboxEventEntity::toDomain)
        .toList();
  }

  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void markPublished(Collection<UUID> eventIds, Instant publishedAt) {
    if (!eventIds.isEmpty()) {
      outbox.markPublished(eventIds, publishedAt);
    }
  }

  private String serialize(DomainEvent event) {
    try {
      return objectMapper.writeValueAsString(event);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Cannot serialize " + event.eventType(), e);
    }
  }
}
