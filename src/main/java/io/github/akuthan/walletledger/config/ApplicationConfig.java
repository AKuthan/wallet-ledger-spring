package io.github.akuthan.walletledger.config;

import io.github.akuthan.walletledger.domain.model.DailyLimitPolicy;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class ApplicationConfig {

  /**
   * PostgreSQL stores timestamps with microsecond precision. Ticking the clock in microseconds
   * means a timestamp read back from the database equals the one that was written, so a replayed
   * response is identical to the original one.
   */
  @Bean
  Clock clock() {
    return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
  }

  @Bean
  DailyLimitPolicy dailyLimitPolicy(WalletProperties properties) {
    return new DailyLimitPolicy(
        properties.limits().dailyTransferCount(), properties.limits().dailyTransferAmount());
  }
}
