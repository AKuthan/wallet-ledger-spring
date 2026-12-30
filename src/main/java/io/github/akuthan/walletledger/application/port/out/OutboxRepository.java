package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.domain.model.OutboxEvent;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface OutboxRepository {

  /**
   * Returns the oldest unpublished events and locks them for the current transaction. Rows locked
   * by another relay instance are skipped, so several relays can run side by side.
   */
  List<OutboxEvent> lockUnpublishedBatch(int batchSize);

  void markPublished(Collection<UUID> eventIds, Instant publishedAt);
}
