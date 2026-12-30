package io.github.akuthan.walletledger.config;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed view of the {@code wallet.*} configuration tree. */
@ConfigurationProperties(prefix = "wallet")
public record WalletProperties(
    Limits limits,
    Idempotency idempotency,
    RateLimit rateLimit,
    Outbox outbox,
    Reconciliation reconciliation) {

  public record Limits(
      long dailyTransferCount, Map<CurrencyCode, BigDecimal> dailyTransferAmount) {}

  public record Idempotency(Duration inProgressTtl, Duration resultTtl) {}

  public record RateLimit(boolean enabled, int requestsPerMinute) {}

  public record Outbox(String topic, long pollIntervalMs, int batchSize) {}

  public record Reconciliation(String cron) {}
}
