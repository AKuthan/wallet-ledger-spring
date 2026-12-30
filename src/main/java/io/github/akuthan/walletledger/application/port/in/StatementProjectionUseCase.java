package io.github.akuthan.walletledger.application.port.in;

import io.github.akuthan.walletledger.domain.event.DomainEvent;

public interface StatementProjectionUseCase {

  /**
   * Applies the event to the daily statement read model.
   *
   * @return false if the event had already been applied (duplicate delivery) and was ignored
   */
  boolean project(DomainEvent event);
}
