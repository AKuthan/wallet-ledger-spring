package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.akuthan.walletledger.application.model.DailyStatement;
import io.github.akuthan.walletledger.application.port.in.TransferCommand;
import io.github.akuthan.walletledger.application.port.in.TransferUseCase;
import io.github.akuthan.walletledger.application.port.in.WalletUseCase;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.event.TopUpCompleted;
import io.github.akuthan.walletledger.domain.event.TransferCompleted;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Transfer;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;

/** Outbox to Kafka to read model, end to end against a real broker. */
class OutboxIntegrationTest extends AbstractIntegrationTest {

  private static final String TOPIC = "wallet.events";
  private static final Duration TIMEOUT = Duration.ofSeconds(30);

  @Autowired private TransferUseCase transfers;
  @Autowired private WalletUseCase wallets;
  @Autowired private KafkaTemplate<String, String> kafka;

  @Test
  void completedTransferIsWrittenToTheOutboxPublishedToKafkaAndProjected() {
    Customer alice = fixtures.customer();
    Wallet source = fixtures.fundedWallet(alice, "100.00", CurrencyCode.EUR);
    Wallet target = fixtures.wallet(fixtures.customer(), CurrencyCode.EUR);

    Transfer transfer =
        transfers
            .transfer(
                new TransferCommand(
                    Actor.customer(alice.id()),
                    newKey(),
                    source.id(),
                    target.id(),
                    Money.of("25.00", CurrencyCode.EUR)))
            .transfer();

    // 1. The event row was committed together with the transfer.
    Map<String, Object> outboxRow =
        jdbc.queryForMap(
            "SELECT event_type, aggregate_type FROM outbox_event WHERE aggregate_id = ?",
            transfer.id());
    assertThat(outboxRow).containsEntry("event_type", "TransferCompleted");
    assertThat(outboxRow).containsEntry("aggregate_type", "Transfer");

    // 2. The relay publishes it and marks it as published.
    await()
        .atMost(TIMEOUT)
        .untilAsserted(
            () ->
                assertThat(
                        jdbc.queryForObject(
                            """
                            SELECT count(*) FROM outbox_event
                            WHERE aggregate_id = ? AND published_at IS NOT NULL
                            """,
                            Integer.class,
                            transfer.id()))
                    .isEqualTo(1));

    // 3. The message really is on the topic, keyed by transfer id, with the type header.
    ConsumerRecord<String, String> message = readFromTopic(transfer.id().toString());
    assertThat(
            new String(message.headers().lastHeader("event-type").value(), StandardCharsets.UTF_8))
        .isEqualTo("TransferCompleted");
    assertThat(message.value())
        .contains(source.id().toString())
        .contains(target.id().toString())
        .contains("25.00");

    // 4. The consumer builds the daily statement (top-up in, transfer out).
    await()
        .atMost(TIMEOUT)
        .untilAsserted(
            () -> {
              DailyStatement statement = todaysStatement(source);
              assertThat(statement.totalIn()).isEqualByComparingTo("100.00");
              assertThat(statement.totalOut()).isEqualByComparingTo("25.00");
              assertThat(statement.transactionCount()).isEqualTo(2);
            });
    await()
        .atMost(TIMEOUT)
        .untilAsserted(
            () -> assertThat(todaysStatement(target).totalIn()).isEqualByComparingTo("25.00"));
  }

  @Test
  void aMessageDeliveredTwiceIsAppliedOnce() throws Exception {
    UUID sourceWallet = UUID.randomUUID();
    UUID targetWallet = UUID.randomUUID();
    UUID sentinelWallet = UUID.randomUUID();
    Instant now = Instant.now();
    TransferCompleted event =
        new TransferCompleted(
            UUID.randomUUID(),
            UUID.randomUUID(),
            sourceWallet,
            targetWallet,
            Money.of("10.00", CurrencyCode.EUR),
            now);
    TopUpCompleted sentinel =
        new TopUpCompleted(
            UUID.randomUUID(),
            UUID.randomUUID(),
            sentinelWallet,
            Money.of("1.00", CurrencyCode.EUR),
            now);

    // Same key, so all three land on one partition and are consumed in this order. Once the
    // sentinel has been applied, both copies of the duplicate must have been handled.
    String partitionKey = "duplicate-test-" + UUID.randomUUID();
    kafka.send(record(partitionKey, event, "TransferCompleted")).get();
    kafka.send(record(partitionKey, event, "TransferCompleted")).get();
    kafka.send(record(partitionKey, sentinel, "TopUpCompleted")).get();

    await()
        .atMost(TIMEOUT)
        .untilAsserted(() -> assertThat(statementRows(sentinelWallet)).hasSize(1));

    List<Map<String, Object>> rows = statementRows(sourceWallet);
    assertThat(rows).hasSize(1);
    assertThat(rows.getFirst().get("transaction_count")).isEqualTo(1);
    assertThat((java.math.BigDecimal) rows.getFirst().get("total_out"))
        .isEqualByComparingTo("10.00");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM processed_event WHERE event_id = ?",
                Integer.class,
                event.eventId()))
        .isEqualTo(1);
  }

  private ProducerRecord<String, String> record(String key, Object event, String eventType)
      throws Exception {
    ProducerRecord<String, String> record =
        new ProducerRecord<>(TOPIC, key, objectMapper.writeValueAsString(event));
    record.headers().add("event-type", eventType.getBytes(StandardCharsets.UTF_8));
    return record;
  }

  private List<Map<String, Object>> statementRows(UUID walletId) {
    return jdbc.queryForList("SELECT * FROM daily_statement WHERE wallet_id = ?", walletId);
  }

  private DailyStatement todaysStatement(Wallet wallet) {
    LocalDate today = LocalDate.now(ZoneOffset.UTC);
    List<DailyStatement> statements =
        wallets.statements(
            Actor.admin("test-admin"), wallet.id(), today.minusDays(1), today.plusDays(1));
    assertThat(statements).hasSize(1);
    return statements.getFirst();
  }

  /** Reads the topic from the beginning with an independent consumer until the key shows up. */
  private ConsumerRecord<String, String> readFromTopic(String key) {
    Map<String, Object> config =
        Map.of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG,
            kafkaBootstrapServers(),
            ConsumerConfig.GROUP_ID_CONFIG,
            "test-" + UUID.randomUUID(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
            "earliest",
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,
            StringDeserializer.class,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,
            StringDeserializer.class);
    List<ConsumerRecord<String, String>> matches = new ArrayList<>();
    try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(config)) {
      consumer.subscribe(List.of(TOPIC));
      await()
          .atMost(TIMEOUT)
          .until(
              () -> {
                consumer
                    .poll(Duration.ofMillis(500))
                    .forEach(
                        r -> {
                          if (key.equals(r.key())) {
                            matches.add(r);
                          }
                        });
                return !matches.isEmpty();
              });
    }
    return matches.getFirst();
  }
}
