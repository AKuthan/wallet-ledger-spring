package io.github.akuthan.walletledger.adapters.messaging;

import io.github.akuthan.walletledger.application.port.out.OutboxRepository;
import io.github.akuthan.walletledger.config.WalletProperties;
import io.github.akuthan.walletledger.domain.model.OutboxEvent;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Publishes outbox rows to Kafka. A row is marked as published only after the broker acknowledged
 * it; if anything fails the transaction rolls back and the batch is retried, so delivery is
 * at-least-once and consumers must be idempotent. Messages are keyed by aggregate id, which keeps
 * the events of one aggregate in order on one partition.
 */
@Component
class OutboxRelay {

  private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
  private static final long SEND_TIMEOUT_SECONDS = 10;

  private final OutboxRepository outbox;
  private final KafkaTemplate<String, String> kafka;
  private final WalletProperties.Outbox properties;
  private final Clock clock;

  OutboxRelay(
      OutboxRepository outbox,
      KafkaTemplate<String, String> kafka,
      WalletProperties properties,
      Clock clock) {
    this.outbox = outbox;
    this.kafka = kafka;
    this.properties = properties.outbox();
    this.clock = clock;
  }

  @Scheduled(fixedDelayString = "${wallet.outbox.poll-interval-ms}")
  @Transactional
  public void publishPending() {
    List<OutboxEvent> batch = outbox.lockUnpublishedBatch(properties.batchSize());
    if (batch.isEmpty()) {
      return;
    }
    List<CompletableFuture<?>> sends =
        batch.stream().<CompletableFuture<?>>map(event -> kafka.send(toRecord(event))).toList();
    try {
      CompletableFuture.allOf(sends.toArray(CompletableFuture[]::new))
          .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while publishing outbox events", e);
    } catch (ExecutionException | TimeoutException e) {
      throw new IllegalStateException("Publishing outbox events failed; batch will be retried", e);
    }
    outbox.markPublished(batch.stream().map(OutboxEvent::id).toList(), clock.instant());
    log.debug("Published {} outbox events", batch.size());
  }

  private ProducerRecord<String, String> toRecord(OutboxEvent event) {
    ProducerRecord<String, String> record =
        new ProducerRecord<>(properties.topic(), event.aggregateId().toString(), event.payload());
    record
        .headers()
        .add(EventHeaders.EVENT_ID, event.id().toString().getBytes(StandardCharsets.UTF_8))
        .add(EventHeaders.EVENT_TYPE, event.eventType().getBytes(StandardCharsets.UTF_8));
    return record;
  }
}
