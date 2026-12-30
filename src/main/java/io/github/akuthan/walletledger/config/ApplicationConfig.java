package io.github.akuthan.walletledger.config;

import io.github.akuthan.walletledger.domain.model.DailyLimitPolicy;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class ApplicationConfig {

  @Bean
  Clock clock() {
    return Clock.systemUTC();
  }

  @Bean
  DailyLimitPolicy dailyLimitPolicy(WalletProperties properties) {
    return new DailyLimitPolicy(
        properties.limits().dailyTransferCount(), properties.limits().dailyTransferAmount());
  }
}
