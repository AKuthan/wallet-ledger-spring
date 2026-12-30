package io.github.akuthan.walletledger.adapters.redis;

import io.github.akuthan.walletledger.application.port.out.RateLimiter;
import io.github.akuthan.walletledger.config.WalletProperties;
import java.time.Clock;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
class RedisConfig {

  @Bean
  RateLimiter rateLimiter(StringRedisTemplate redis, WalletProperties properties, Clock clock) {
    if (!properties.rateLimit().enabled()) {
      return key -> true;
    }
    return new RedisRateLimiter(
        redis, properties.rateLimit().requestsPerMinute(), Duration.ofMinutes(1), clock);
  }
}
