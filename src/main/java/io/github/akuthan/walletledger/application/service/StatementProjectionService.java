package io.github.akuthan.walletledger.application.service;

import io.github.akuthan.walletledger.application.port.in.StatementProjectionUseCase;
import io.github.akuthan.walletledger.application.port.out.ProcessedEventRepository;
import io.github.akuthan.walletledger.application.port.out.StatementRepository;
import io.github.akuthan.walletledger.domain.event.DomainEvent;
import io.github.akuthan.walletledger.domain.event.TopUpCompleted;
import io.github.akuthan.walletledger.domain.event.TransferCompleted;
import io.github.akuthan.walletledger.domain.event.TransferReversed;
import io.github.akuthan.walletledger.domain.event.WithdrawalCompleted;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds the daily statement read model from domain events. The "already processed" marker and the
 * statement update share one transaction, so a redelivered event changes nothing.
 */
@Service
public class StatementProjectionService implements StatementProjectionUseCase {

  static final String CONSUMER = "daily-statement";

  private final ProcessedEventRepository processedEvents;
  private final StatementRepository statements;

  public StatementProjectionService(
      ProcessedEventRepository processedEvents, StatementRepository statements) {
    this.processedEvents = processedEvents;
    this.statements = statements;
  }

  @Override
  @Transactional
  public boolean project(DomainEvent event) {
    if (!processedEvents.markProcessed(CONSUMER, event.eventId())) {
      return false;
    }
    LocalDate date = LocalDate.ofInstant(event.occurredAt(), ZoneOffset.UTC);
    switch (event) {
      case TransferCompleted e -> {
        statements.addOutflow(e.sourceWalletId(), date, e.amount());
        statements.addInflow(e.targetWalletId(), date, e.amount());
      }
      case TransferReversed e -> {
        statements.addInflow(e.sourceWalletId(), date, e.amount());
        statements.addOutflow(e.targetWalletId(), date, e.amount());
      }
      case TopUpCompleted e -> statements.addInflow(e.walletId(), date, e.amount());
      case WithdrawalCompleted e -> statements.addOutflow(e.walletId(), date, e.amount());
    }
    return true;
  }
}
