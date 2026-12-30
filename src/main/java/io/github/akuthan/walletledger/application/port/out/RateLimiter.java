package io.github.akuthan.walletledger.application.port.out;

public interface RateLimiter {

  /**
   * @return true if the caller identified by {@code key} may proceed, false if it is over its limit
   */
  boolean tryAcquire(String key);
}
