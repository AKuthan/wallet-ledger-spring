package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.OutboxEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "outbox_event")
class OutboxEventEntity {

  @Id private UUID id;

  @Column(name = "aggregate_type", nullable = false, length = 50)
  private String aggregateType;

  @Column(name = "aggregate_id", nullable = false)
  private UUID aggregateId;

  @Column(name = "event_type", nullable = false, length = 100)
  private String eventType;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private String payload;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "published_at")
  private Instant publishedAt;

  protected OutboxEventEntity() {}

  static OutboxEventEntity from(OutboxEvent event) {
    OutboxEventEntity entity = new OutboxEventEntity();
    entity.id = event.id();
    entity.aggregateType = event.aggregateType();
    entity.aggregateId = event.aggregateId();
    entity.eventType = event.eventType();
    entity.payload = event.payload();
    entity.createdAt = event.createdAt();
    return entity;
  }

  OutboxEvent toDomain() {
    return new OutboxEvent(id, aggregateType, aggregateId, eventType, payload, createdAt);
  }
}
