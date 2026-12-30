package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.application.port.out.WalletRepository;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Wallet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class WalletPersistenceAdapter implements WalletRepository {

  private final JpaRepositories.Wallets wallets;

  WalletPersistenceAdapter(JpaRepositories.Wallets wallets) {
    this.wallets = wallets;
  }

  @Override
  public Wallet save(Wallet wallet) {
    return wallets.save(WalletEntity.from(wallet)).toDomain();
  }

  @Override
  public Optional<Wallet> findById(UUID id) {
    return wallets.findById(id).map(WalletEntity::toDomain);
  }

  @Override
  public Optional<Wallet> findByIdForUpdate(UUID id) {
    return wallets.findByIdForUpdate(id).map(WalletEntity::toDomain);
  }

  @Override
  public List<Wallet> findByCustomerId(UUID customerId) {
    return wallets.findByCustomerIdOrderByCreatedAt(customerId).stream()
        .map(WalletEntity::toDomain)
        .toList();
  }

  @Override
  public boolean existsByCustomerIdAndCurrency(UUID customerId, CurrencyCode currency) {
    return wallets.existsByCustomerIdAndCurrency(customerId, currency);
  }
}
