package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Wallet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletRepository {

  Wallet save(Wallet wallet);

  Optional<Wallet> findById(UUID id);

  /** Loads the wallet and holds a row lock until the surrounding transaction ends. */
  Optional<Wallet> findByIdForUpdate(UUID id);

  List<Wallet> findByCustomerId(UUID customerId);

  boolean existsByCustomerIdAndCurrency(UUID customerId, CurrencyCode currency);
}
