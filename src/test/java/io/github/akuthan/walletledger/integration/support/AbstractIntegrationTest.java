package io.github.akuthan.walletledger.integration.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;

/**
 * Base class for integration tests. PostgreSQL, Kafka and Redis run in containers that are started
 * once and shared by every test class, so the Spring context is also built only once.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
public abstract class AbstractIntegrationTest {

  private static final int REDIS_PORT = 6379;

  static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
  static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:3.9.1");
  static final GenericContainer<?> REDIS =
      new GenericContainer<>("redis:7-alpine").withExposedPorts(REDIS_PORT);

  static {
    Startables.deepStart(POSTGRES, KAFKA, REDIS).join();
  }

  @DynamicPropertySource
  static void infrastructureProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
    registry.add("spring.datasource.username", POSTGRES::getUsername);
    registry.add("spring.datasource.password", POSTGRES::getPassword);
    registry.add("spring.kafka.bootstrap-servers", KAFKA::getBootstrapServers);
    registry.add("spring.data.redis.host", REDIS::getHost);
    registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(REDIS_PORT));
  }

  @Autowired protected MockMvc mvc;
  @Autowired protected Fixtures fixtures;
  @Autowired protected JdbcTemplate jdbc;
  @Autowired protected ObjectMapper objectMapper;

  protected static String kafkaBootstrapServers() {
    return KAFKA.getBootstrapServers();
  }

  protected ResultActions postTransfer(
      String bearerToken, String idempotencyKey, UUID source, UUID target, String amount)
      throws Exception {
    return mvc.perform(
        post("/api/v1/transfers")
            .header(HttpHeaders.AUTHORIZATION, bearerToken)
            .header("Idempotency-Key", idempotencyKey)
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                """
                {"sourceWalletId":"%s","targetWalletId":"%s","amount":%s,"currency":"EUR"}
                """
                    .formatted(source, target, amount)));
  }

  protected static String newKey() {
    return "key-" + UUID.randomUUID();
  }
}
