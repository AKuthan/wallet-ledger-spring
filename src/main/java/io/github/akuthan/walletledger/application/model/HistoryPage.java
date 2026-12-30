package io.github.akuthan.walletledger.application.model;

import java.util.List;
import java.util.Optional;

/**
 * A page of history, newest first. {@code nextCursor} is the sequence to continue after, or empty
 * when there are no older items.
 */
public record HistoryPage(List<HistoryItem> items, Optional<Long> nextCursor) {

  public HistoryPage {
    items = List.copyOf(items);
  }
}
