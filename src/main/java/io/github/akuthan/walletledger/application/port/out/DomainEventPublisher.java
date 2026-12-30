package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.domain.event.DomainEvent;

/**
 * Records a domain event as part of the current database transaction. Delivery to the message
 * broker happens later and separately (transactional outbox).
 */
public interface DomainEventPublisher {

  void publish(DomainEvent event);
}
