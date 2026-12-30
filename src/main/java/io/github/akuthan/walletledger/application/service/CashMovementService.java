package io.github.akuthan.walletledger.application.service;

import io.github.akuthan.walletledger.application.exception.ApplicationException;
import io.github.akuthan.walletledger.application.port.in.CashMovementUseCase;
import io.github.akuthan.walletledger.application.port.out.CashMovementRepository;
import io.github.akuthan.walletledger.application.port.out.DomainEventPublisher;
import io.github.akuthan.walletledger.application.port.out.LedgerRepository;
import io.github.akuthan.walletledger.application.port.out.WalletRepository;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.event.TopUpCompleted;
import io.github.akuthan.walletledger.domain.event.WithdrawalCompleted;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Posting;
import io.github.akuthan.walletledger.domain.model.TopUp;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.domain.model.Withdrawal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Top-ups and withdrawals. Both post against the currency's settlement account, which stands for
 * money outside the platform, so the ledger stays balanced.
 */
@Service
public class CashMovementService implements CashMovementUseCase {

  private final WalletRepository wallets;
  private final LedgerRepository ledger;
  private final CashMovementRepository movements;
  private final DomainEventPublisher events;
  private final Clock clock;

  public CashMovementService(
      WalletRepository wallets,
      LedgerRepository ledger,
      CashMovementRepository movements,
      DomainEventPublisher events,
      Clock clock) {
    this.wallets = wallets;
    this.ledger = ledger;
    this.movements = movements;
    this.events = events;
    this.clock = clock;
  }

  @Override
  @Transactional
  public TopUp topUp(Actor actor, UUID walletId, Money amount) {
    Instant now = clock.instant();
    Wallet wallet = lockOwnedWallet(actor, walletId);
    TopUp topUp = new TopUp(UUID.randomUUID(), wallet.id(), amount, now);

    Wallet credited = wallet.credit(amount);
    ledger.append(
        LedgerTransaction.post(
            LedgerTransaction.Type.TOP_UP,
            topUp.id(),
            now,
            List.of(
                Posting.debit(ledger.settlementAccountId(amount.currency()), amount),
                Posting.credit(wallet.ledgerAccountId(), amount))));
    wallets.save(credited);
    movements.save(topUp);
    events.publish(new TopUpCompleted(UUID.randomUUID(), topUp.id(), wallet.id(), amount, now));
    return topUp;
  }

  @Override
  @Transactional
  public Withdrawal withdraw(Actor actor, UUID walletId, Money amount) {
    Instant now = clock.instant();
    Wallet wallet = lockOwnedWallet(actor, walletId);
    Withdrawal withdrawal = new Withdrawal(UUID.randomUUID(), wallet.id(), amount, now);

    Wallet debited = wallet.debit(amount);
    ledger.append(
        LedgerTransaction.post(
            LedgerTransaction.Type.WITHDRAWAL,
            withdrawal.id(),
            now,
            List.of(
                Posting.debit(wallet.ledgerAccountId(), amount),
                Posting.credit(ledger.settlementAccountId(amount.currency()), amount))));
    wallets.save(debited);
    movements.save(withdrawal);
    events.publish(
        new WithdrawalCompleted(UUID.randomUUID(), withdrawal.id(), wallet.id(), amount, now));
    return withdrawal;
  }

  private Wallet lockOwnedWallet(Actor actor, UUID walletId) {
    Wallet wallet =
        wallets
            .findByIdForUpdate(walletId)
            .orElseThrow(() -> new ApplicationException.NotFound("Wallet", walletId));
    if (!actor.owns(wallet.customerId())) {
      throw new ApplicationException.Forbidden("You can only move money in your own wallets");
    }
    return wallet;
  }
}
