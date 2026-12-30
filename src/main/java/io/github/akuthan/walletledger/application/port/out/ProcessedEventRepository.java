package io.github.akuthan.walletledger.application.port.out;

import java.util.UUID;

public interface ProcessedEventRepository {

  /**
   * Atomically records that {@code consumer} handled the event.
   *
   * @return true if this is the first time, false if the event had been recorded before
   */
  boolean markProcessed(String consumer, UUID eventId);
}
