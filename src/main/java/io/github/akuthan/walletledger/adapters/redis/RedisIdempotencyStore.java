package io.github.akuthan.walletledger.adapters.redis;

import io.github.akuthan.walletledger.application.model.IdempotencyState;
import io.github.akuthan.walletledger.application.port.out.IdempotencyStore;
import io.github.akuthan.walletledger.config.WalletProperties;
import java.time.Duration;
import java.util.UUID;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Idempotency keys in Redis. {@code SET NX} makes claiming a key atomic across all application
 * instances. A claimed key holds "PENDING" with a short TTL (so a crashed request cannot block the
 * key forever) and then "DONE:&lt;transferId&gt;" with a long TTL.
 */
@Component
class RedisIdempotencyStore implements IdempotencyStore {

  private static final String PENDING = "PENDING";
  private static final String DONE_PREFIX = "DONE:";

  private final StringRedisTemplate redis;
  private final Duration inProgressTtl;
  private final Duration resultTtl;

  RedisIdempotencyStore(StringRedisTemplate redis, WalletProperties properties) {
    this.redis = redis;
    this.inProgressTtl = properties.idempotency().inProgressTtl();
    this.resultTtl = properties.idempotency().resultTtl();
  }

  @Override
  public IdempotencyState begin(UUID customerId, String idempotencyKey) {
    String key = key(customerId, idempotencyKey);
    // Retry covers the tiny window where the key expires between SET NX and GET.
    for (int attempt = 0; attempt < 3; attempt++) {
      if (Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key, PENDING, inProgressTtl))) {
        return new IdempotencyState.Acquired();
      }
      String value = redis.opsForValue().get(key);
      if (value == null) {
        continue;
      }
      if (value.startsWith(DONE_PREFIX)) {
        return new IdempotencyState.Completed(
            UUID.fromString(value.substring(DONE_PREFIX.length())));
      }
      return new IdempotencyState.InProgress();
    }
    return new IdempotencyState.InProgress();
  }

  @Override
  public void complete(UUID customerId, String idempotencyKey, UUID transferId) {
    redis.opsForValue().set(key(customerId, idempotencyKey), DONE_PREFIX + transferId, resultTtl);
  }

  @Override
  public void release(UUID customerId, String idempotencyKey) {
    redis.delete(key(customerId, idempotencyKey));
  }

  private static String key(UUID customerId, String idempotencyKey) {
    return "idempotency:transfer:" + customerId + ":" + idempotencyKey;
  }
}
