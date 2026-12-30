package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.akuthan.walletledger.adapters.redis.RedisRateLimiter;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

class RateLimiterIntegrationTest extends AbstractIntegrationTest {

  @Autowired private StringRedisTemplate redis;

  @Test
  void allowsUpToTheLimitPerCallerAndWindow() {
    RedisRateLimiter limiter =
        new RedisRateLimiter(redis, 3, Duration.ofMinutes(10), Clock.systemUTC());
    String caller = "sub:" + UUID.randomUUID();
    String otherCaller = "sub:" + UUID.randomUUID();

    assertThat(limiter.tryAcquire(caller)).isTrue();
    assertThat(limiter.tryAcquire(caller)).isTrue();
    assertThat(limiter.tryAcquire(caller)).isTrue();
    assertThat(limiter.tryAcquire(caller)).isFalse();
    assertThat(limiter.tryAcquire(otherCaller)).isTrue();
  }
}
