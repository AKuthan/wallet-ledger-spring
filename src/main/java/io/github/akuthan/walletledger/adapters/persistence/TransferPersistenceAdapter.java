package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.application.port.out.TransferRepository;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Transfer;
import io.github.akuthan.walletledger.domain.model.TransferStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class TransferPersistenceAdapter implements TransferRepository {

  private final JpaRepositories.Transfers transfers;

  TransferPersistenceAdapter(JpaRepositories.Transfers transfers) {
    this.transfers = transfers;
  }

  @Override
  public Transfer save(Transfer transfer) {
    return transfers.save(TransferEntity.from(transfer)).toDomain();
  }

  @Override
  public Optional<Transfer> findById(UUID id) {
    return transfers.findById(id).map(TransferEntity::toDomain);
  }

  @Override
  public Optional<Transfer> findByIdForUpdate(UUID id) {
    return transfers.findByIdForUpdate(id).map(TransferEntity::toDomain);
  }

  @Override
  public Optional<Transfer> findByIdempotencyKey(UUID initiatorCustomerId, String idempotencyKey) {
    return transfers
        .findByInitiatorCustomerIdAndIdempotencyKey(initiatorCustomerId, idempotencyKey)
        .map(TransferEntity::toDomain);
  }

  @Override
  public BigDecimal completedAmountSince(
      UUID initiatorCustomerId, CurrencyCode currency, Instant since) {
    return transfers.sumAmount(initiatorCustomerId, currency, TransferStatus.COMPLETED, since);
  }

  @Override
  public long completedCountSince(UUID initiatorCustomerId, Instant since) {
    return transfers.countByInitiatorCustomerIdAndStatusAndCreatedAtGreaterThanEqual(
        initiatorCustomerId, TransferStatus.COMPLETED, since);
  }
}
