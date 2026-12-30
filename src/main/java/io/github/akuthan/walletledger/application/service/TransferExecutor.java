package io.github.akuthan.walletledger.application.service;

import io.github.akuthan.walletledger.application.exception.ApplicationException;
import io.github.akuthan.walletledger.application.port.in.TransferCommand;
import io.github.akuthan.walletledger.application.port.out.CustomerRepository;
import io.github.akuthan.walletledger.application.port.out.DomainEventPublisher;
import io.github.akuthan.walletledger.application.port.out.LedgerRepository;
import io.github.akuthan.walletledger.application.port.out.TransferRepository;
import io.github.akuthan.walletledger.application.port.out.WalletRepository;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.event.TransferCompleted;
import io.github.akuthan.walletledger.domain.event.TransferReversed;
import io.github.akuthan.walletledger.domain.exception.DomainException;
import io.github.akuthan.walletledger.domain.model.DailyLimitPolicy;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Posting;
import io.github.akuthan.walletledger.domain.model.Transfer;
import io.github.akuthan.walletledger.domain.model.TransferFailureReason;
import io.github.akuthan.walletledger.domain.model.Wallet;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The transactional core of a transfer: everything in here happens in one database transaction, so
 * ledger entries, wallet balances, the transfer row and the outbox event commit or roll back
 * together.
 *
 * <p>Lock order is fixed to rule out deadlocks: (1) the initiating customer row, (2) the transfer
 * row when reversing, (3) the wallet rows in ascending id order.
 */
@Component
public class TransferExecutor {

  private final CustomerRepository customers;
  private final WalletRepository wallets;
  private final TransferRepository transfers;
  private final LedgerRepository ledger;
  private final DomainEventPublisher events;
  private final DailyLimitPolicy dailyLimits;
  private final Clock clock;

  public TransferExecutor(
      CustomerRepository customers,
      WalletRepository wallets,
      TransferRepository transfers,
      LedgerRepository ledger,
      DomainEventPublisher events,
      DailyLimitPolicy dailyLimits,
      Clock clock) {
    this.customers = customers;
    this.wallets = wallets;
    this.transfers = transfers;
    this.ledger = ledger;
    this.events = events;
    this.dailyLimits = dailyLimits;
    this.clock = clock;
  }

  @Transactional
  public Transfer execute(UUID customerId, TransferCommand command) {
    Instant now = clock.instant();
    Money amount = command.amount();

    // Serializes all transfers of one customer, which makes the daily limit check race-free.
    customers
        .findByIdForUpdate(customerId)
        .orElseThrow(() -> new ApplicationException.NotFound("Customer", customerId));

    Map<UUID, Wallet> locked = lockInOrder(command.sourceWalletId(), command.targetWalletId());
    Wallet source = locked.get(command.sourceWalletId());
    Wallet target = locked.get(command.targetWalletId());

    if (!source.customerId().equals(customerId)) {
      throw new ApplicationException.Forbidden("You can only move money from your own wallets");
    }
    requireCurrency(source, amount);
    requireCurrency(target, amount);

    Transfer transfer =
        Transfer.initiate(
            UUID.randomUUID(),
            customerId,
            source.id(),
            target.id(),
            amount,
            command.idempotencyKey(),
            now);

    Optional<TransferFailureReason> rejection = rejectionFor(customerId, source, amount, now);
    if (rejection.isPresent()) {
      // The attempt is kept as a FAILED transfer; no ledger entries are written.
      return transfers.save(transfer.fail(rejection.get()));
    }

    ledger.append(
        LedgerTransaction.post(
            LedgerTransaction.Type.TRANSFER,
            transfer.id(),
            now,
            List.of(
                Posting.debit(source.ledgerAccountId(), amount),
                Posting.credit(target.ledgerAccountId(), amount))));
    wallets.save(source.debit(amount));
    wallets.save(target.credit(amount));
    Transfer completed = transfers.save(transfer.complete(now));
    events.publish(
        new TransferCompleted(
            UUID.randomUUID(), completed.id(), source.id(), target.id(), amount, now));
    return completed;
  }

  @Transactional
  public Transfer reverse(Actor actor, UUID transferId) {
    if (!actor.isAdmin()) {
      throw new ApplicationException.Forbidden("Only administrators can reverse transfers");
    }
    Instant now = clock.instant();
    Transfer transfer =
        transfers
            .findByIdForUpdate(transferId)
            .orElseThrow(() -> new ApplicationException.NotFound("Transfer", transferId));
    Transfer reversed = transfer.reverse(now);

    Map<UUID, Wallet> locked = lockInOrder(transfer.sourceWalletId(), transfer.targetWalletId());
    Wallet source = locked.get(transfer.sourceWalletId());
    Wallet target = locked.get(transfer.targetWalletId());

    LedgerTransaction original =
        ledger
            .findByReference(LedgerTransaction.Type.TRANSFER, transfer.id())
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "Completed transfer %s has no ledger transaction".formatted(transferId)));

    // Compensating entries: the original rows stay exactly as they were written.
    ledger.append(original.reversal(now));
    wallets.save(target.debit(transfer.amount()));
    wallets.save(source.credit(transfer.amount()));
    Transfer saved = transfers.save(reversed);
    events.publish(
        new TransferReversed(
            UUID.randomUUID(), saved.id(), source.id(), target.id(), transfer.amount(), now));
    return saved;
  }

  private Optional<TransferFailureReason> rejectionFor(
      UUID customerId, Wallet source, Money amount, Instant now) {
    Instant startOfDay =
        LocalDate.ofInstant(now, ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
    Money completedToday =
        new Money(
            transfers.completedAmountSince(customerId, amount.currency(), startOfDay),
            amount.currency());
    long countToday = transfers.completedCountSince(customerId, startOfDay);
    return dailyLimits
        .evaluate(amount, completedToday, countToday)
        .or(
            () ->
                source.canDebit(amount)
                    ? Optional.empty()
                    : Optional.of(TransferFailureReason.INSUFFICIENT_FUNDS));
  }

  /** Locks both wallets in ascending id order, regardless of transfer direction. */
  private Map<UUID, Wallet> lockInOrder(UUID first, UUID second) {
    Map<UUID, Wallet> locked = new HashMap<>();
    Stream.of(first, second)
        .sorted()
        .forEach(
            id ->
                locked.put(
                    id,
                    wallets
                        .findByIdForUpdate(id)
                        .orElseThrow(() -> new ApplicationException.NotFound("Wallet", id))));
    return locked;
  }

  private static void requireCurrency(Wallet wallet, Money amount) {
    if (wallet.currency() != amount.currency()) {
      throw new DomainException.CurrencyMismatch(wallet.currency(), amount.currency());
    }
  }
}
