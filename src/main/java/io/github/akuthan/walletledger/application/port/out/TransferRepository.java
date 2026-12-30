package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Transfer;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface TransferRepository {

  Transfer save(Transfer transfer);

  Optional<Transfer> findById(UUID id);

  Optional<Transfer> findByIdForUpdate(UUID id);

  Optional<Transfer> findByIdempotencyKey(UUID initiatorCustomerId, String idempotencyKey);

  BigDecimal completedAmountSince(UUID initiatorCustomerId, CurrencyCode currency, Instant since);

  long completedCountSince(UUID initiatorCustomerId, Instant since);
}
