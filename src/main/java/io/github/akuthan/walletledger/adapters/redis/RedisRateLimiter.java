package io.github.akuthan.walletledger.adapters.redis;

import io.github.akuthan.walletledger.application.port.out.RateLimiter;
import java.time.Clock;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Fixed-window rate limiter: one Redis counter per caller per window. INCR is atomic, so the limit
 * holds across all application instances.
 */
public class RedisRateLimiter implements RateLimiter {

  private final StringRedisTemplate redis;
  private final int limit;
  private final Duration window;
  private final Clock clock;

  public RedisRateLimiter(StringRedisTemplate redis, int limit, Duration window, Clock clock) {
    this.redis = redis;
    this.limit = limit;
    this.window = window;
    this.clock = clock;
  }

  @Override
  public boolean tryAcquire(String key) {
    long windowIndex = clock.instant().toEpochMilli() / window.toMillis();
    String counterKey = "ratelimit:" + key + ":" + windowIndex;
    Long count = redis.opsForValue().increment(counterKey);
    if (count != null && count == 1L) {
      redis.expire(counterKey, window.multipliedBy(2));
    }
    return count != null && count <= limit;
  }
}
