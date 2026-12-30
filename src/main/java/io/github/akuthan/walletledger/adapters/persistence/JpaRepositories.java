package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.LedgerAccount;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import io.github.akuthan.walletledger.domain.model.TransferStatus;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data repositories. They are package-private: only the adapters in here use them. */
final class JpaRepositories {

  private JpaRepositories() {}

  interface Customers extends JpaRepository<CustomerEntity, UUID> {

    boolean existsByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CustomerEntity c where c.id = :id")
    Optional<CustomerEntity> findByIdForUpdate(@Param("id") UUID id);
  }

  interface Wallets extends JpaRepository<WalletEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WalletEntity w where w.id = :id")
    Optional<WalletEntity> findByIdForUpdate(@Param("id") UUID id);

    List<WalletEntity> findByCustomerIdOrderByCreatedAt(UUID customerId);

    boolean existsByCustomerIdAndCurrency(UUID customerId, CurrencyCode currency);
  }

  interface LedgerAccounts extends JpaRepository<LedgerAccountEntity, UUID> {

    Optional<LedgerAccountEntity> findByTypeAndCurrency(
        LedgerAccount.Type type, CurrencyCode currency);
  }

  interface LedgerTransactions extends JpaRepository<LedgerTransactionEntity, UUID> {

    Optional<LedgerTransactionEntity> findByTypeAndReferenceId(
        LedgerTransaction.Type type, UUID referenceId);
  }

  interface LedgerEntries extends JpaRepository<LedgerEntryEntity, Long> {

    List<LedgerEntryEntity> findByTransactionIdOrderBySeq(UUID transactionId);

    @Query(
        """
        select new io.github.akuthan.walletledger.adapters.persistence.HistoryRow(
            e.seq, e.entryId, e.transactionId, t.type, t.referenceId,
            e.direction, e.amount, e.currency, e.createdAt)
        from LedgerEntryEntity e
        join LedgerTransactionEntity t on t.id = e.transactionId
        where e.accountId = :accountId and e.seq < :beforeSeq
        order by e.seq desc
        """)
    List<HistoryRow> history(
        @Param("accountId") UUID accountId, @Param("beforeSeq") long beforeSeq, Limit limit);
  }

  interface Transfers extends JpaRepository<TransferEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TransferEntity t where t.id = :id")
    Optional<TransferEntity> findByIdForUpdate(@Param("id") UUID id);

    Optional<TransferEntity> findByInitiatorCustomerIdAndIdempotencyKey(
        UUID initiatorCustomerId, String idempotencyKey);

    @Query(
        """
        select coalesce(sum(t.amount), 0) from TransferEntity t
        where t.initiatorCustomerId = :customerId and t.currency = :currency
          and t.status = :status and t.createdAt >= :since
        """)
    BigDecimal sumAmount(
        @Param("customerId") UUID customerId,
        @Param("currency") CurrencyCode currency,
        @Param("status") TransferStatus status,
        @Param("since") Instant since);

    long countByInitiatorCustomerIdAndStatusAndCreatedAtGreaterThanEqual(
        UUID initiatorCustomerId, TransferStatus status, Instant since);
  }

  interface TopUps extends JpaRepository<TopUpEntity, UUID> {}

  interface Withdrawals extends JpaRepository<WithdrawalEntity, UUID> {}

  interface Outbox extends JpaRepository<OutboxEventEntity, UUID> {

    @Query(
        value =
            """
            SELECT * FROM outbox_event
            WHERE published_at IS NULL
            ORDER BY created_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """,
        nativeQuery = true)
    List<OutboxEventEntity> lockUnpublishedBatch(@Param("batchSize") int batchSize);

    @Modifying
    @Query("update OutboxEventEntity e set e.publishedAt = :publishedAt where e.id in :ids")
    void markPublished(@Param("ids") Collection<UUID> ids, @Param("publishedAt") Instant at);
  }
}
