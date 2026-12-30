package io.github.akuthan.walletledger.application.service;

import io.github.akuthan.walletledger.application.exception.ApplicationException;
import io.github.akuthan.walletledger.application.model.DailyStatement;
import io.github.akuthan.walletledger.application.model.HistoryItem;
import io.github.akuthan.walletledger.application.model.HistoryPage;
import io.github.akuthan.walletledger.application.port.in.WalletUseCase;
import io.github.akuthan.walletledger.application.port.out.CustomerRepository;
import io.github.akuthan.walletledger.application.port.out.LedgerRepository;
import io.github.akuthan.walletledger.application.port.out.StatementRepository;
import io.github.akuthan.walletledger.application.port.out.WalletRepository;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.LedgerAccount;
import io.github.akuthan.walletledger.domain.model.Wallet;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService implements WalletUseCase {

  static final int MAX_PAGE_SIZE = 100;

  private final WalletRepository wallets;
  private final CustomerRepository customers;
  private final LedgerRepository ledger;
  private final StatementRepository statements;
  private final Clock clock;

  public WalletService(
      WalletRepository wallets,
      CustomerRepository customers,
      LedgerRepository ledger,
      StatementRepository statements,
      Clock clock) {
    this.wallets = wallets;
    this.customers = customers;
    this.ledger = ledger;
    this.statements = statements;
    this.clock = clock;
  }

  @Override
  @Transactional
  public Wallet open(Actor actor, UUID customerId, CurrencyCode currency) {
    requireAccess(actor, customerId);
    // Locking the customer serializes concurrent "open wallet" calls for the same customer.
    customers
        .findByIdForUpdate(customerId)
        .orElseThrow(() -> new ApplicationException.NotFound("Customer", customerId));
    if (wallets.existsByCustomerIdAndCurrency(customerId, currency)) {
      throw new ApplicationException.Conflict(
          "Customer already has a %s wallet".formatted(currency));
    }
    Instant now = clock.instant();
    LedgerAccount account =
        ledger.saveAccount(LedgerAccount.forWallet(UUID.randomUUID(), currency, now));
    return wallets.save(Wallet.open(UUID.randomUUID(), customerId, currency, account.id(), now));
  }

  @Override
  @Transactional(readOnly = true)
  public Wallet get(Actor actor, UUID walletId) {
    Wallet wallet =
        wallets
            .findById(walletId)
            .orElseThrow(() -> new ApplicationException.NotFound("Wallet", walletId));
    requireAccess(actor, wallet.customerId());
    return wallet;
  }

  @Override
  @Transactional(readOnly = true)
  public List<Wallet> listForCustomer(Actor actor, UUID customerId) {
    requireAccess(actor, customerId);
    return wallets.findByCustomerId(customerId);
  }

  @Override
  @Transactional(readOnly = true)
  public HistoryPage history(Actor actor, UUID walletId, Optional<Long> cursor, int limit) {
    Wallet wallet = get(actor, walletId);
    int pageSize = Math.clamp(limit, 1, MAX_PAGE_SIZE);
    // Fetch one extra row to learn whether another page exists.
    List<HistoryItem> rows =
        ledger.history(wallet.ledgerAccountId(), cursor.orElse(Long.MAX_VALUE), pageSize + 1);
    if (rows.size() <= pageSize) {
      return new HistoryPage(rows, Optional.empty());
    }
    List<HistoryItem> page = rows.subList(0, pageSize);
    return new HistoryPage(page, Optional.of(page.getLast().sequence()));
  }

  @Override
  @Transactional(readOnly = true)
  public List<DailyStatement> statements(Actor actor, UUID walletId, LocalDate from, LocalDate to) {
    Wallet wallet = get(actor, walletId);
    return statements.find(wallet.id(), from, to);
  }

  private static void requireAccess(Actor actor, UUID ownerCustomerId) {
    if (!actor.canView(ownerCustomerId)) {
      throw new ApplicationException.Forbidden("You can only access your own wallets");
    }
  }
}
