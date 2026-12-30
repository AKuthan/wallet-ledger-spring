package io.github.akuthan.walletledger.adapters.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import io.github.akuthan.walletledger.application.port.in.StatementProjectionUseCase;
import io.github.akuthan.walletledger.domain.event.DomainEvent;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Feeds wallet events into the daily statement projection. Offsets are committed per record after
 * the handler returns; a crash in between leads to a redelivery, which the projection ignores.
 */
@Component
class WalletEventListener {

  private static final Logger log = LoggerFactory.getLogger(WalletEventListener.class);

  private final DomainEventDecoder decoder;
  private final StatementProjectionUseCase projection;

  WalletEventListener(DomainEventDecoder decoder, StatementProjectionUseCase projection) {
    this.decoder = decoder;
    this.projection = projection;
  }

  @KafkaListener(topics = "${wallet.outbox.topic}")
  public void onMessage(ConsumerRecord<String, String> record) {
    String eventType = header(record, EventHeaders.EVENT_TYPE).orElse("unknown");
    Optional<DomainEvent> event;
    try {
      event = decoder.decode(eventType, record.value());
    } catch (JsonProcessingException e) {
      // A malformed message will never become readable; skip it instead of blocking the partition.
      log.error(
          "Skipping unreadable {} event at {}-{}@{}",
          eventType,
          record.topic(),
          record.partition(),
          record.offset(),
          e);
      return;
    }
    if (event.isEmpty()) {
      log.warn("Ignoring event of unknown type {}", eventType);
      return;
    }
    boolean applied = projection.project(event.get());
    if (!applied) {
      log.info("Ignored duplicate delivery of event {}", event.get().eventId());
    }
  }

  private static Optional<String> header(ConsumerRecord<?, ?> record, String name) {
    Header header = record.headers().lastHeader(name);
    return Optional.ofNullable(header).map(h -> new String(h.value(), StandardCharsets.UTF_8));
  }
}
