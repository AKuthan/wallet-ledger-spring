package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.application.model.HistoryItem;
import io.github.akuthan.walletledger.application.port.out.LedgerRepository;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.LedgerAccount;
import io.github.akuthan.walletledger.domain.model.LedgerEntry;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;

@Repository
class LedgerPersistenceAdapter implements LedgerRepository {

  private final JpaRepositories.LedgerAccounts accounts;
  private final JpaRepositories.LedgerTransactions transactions;
  private final JpaRepositories.LedgerEntries entries;
  private final EntityManager entityManager;
  private final Map<CurrencyCode, UUID> settlementAccounts = new ConcurrentHashMap<>();

  LedgerPersistenceAdapter(
      JpaRepositories.LedgerAccounts accounts,
      JpaRepositories.LedgerTransactions transactions,
      JpaRepositories.LedgerEntries entries,
      EntityManager entityManager) {
    this.accounts = accounts;
    this.transactions = transactions;
    this.entries = entries;
    this.entityManager = entityManager;
  }

  @Override
  public LedgerAccount saveAccount(LedgerAccount account) {
    entityManager.persist(LedgerAccountEntity.from(account));
    return account;
  }

  @Override
  public UUID settlementAccountId(CurrencyCode currency) {
    // Settlement accounts are created by a migration and never change, so caching is safe.
    return settlementAccounts.computeIfAbsent(
        currency,
        c ->
            accounts
                .findByTypeAndCurrency(LedgerAccount.Type.SETTLEMENT, c)
                .map(account -> account.toDomain().id())
                .orElseThrow(
                    () -> new IllegalStateException("No settlement account for currency " + c)));
  }

  @Override
  public void append(LedgerTransaction transaction) {
    // persist() rather than save(): ledger rows are insert-only, a merge is never wanted.
    entityManager.persist(LedgerTransactionEntity.from(transaction));
    transaction.entries().forEach(entry -> entityManager.persist(LedgerEntryEntity.from(entry)));
  }

  @Override
  public Optional<LedgerTransaction> findByReference(
      LedgerTransaction.Type type, UUID referenceId) {
    return transactions
        .findByTypeAndReferenceId(type, referenceId)
        .map(
            transaction -> {
              List<LedgerEntry> lines =
                  entries.findByTransactionIdOrderBySeq(transaction.id()).stream()
                      .map(LedgerEntryEntity::toDomain)
                      .toList();
              return transaction.toDomain(lines);
            });
  }

  @Override
  public List<HistoryItem> history(UUID accountId, long beforeSequence, int limit) {
    return entries.history(accountId, beforeSequence, Limit.of(limit)).stream()
        .map(HistoryRow::toDomain)
        .toList();
  }
}
