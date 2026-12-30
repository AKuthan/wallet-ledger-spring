package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.application.port.out.CashMovementRepository;
import io.github.akuthan.walletledger.domain.model.TopUp;
import io.github.akuthan.walletledger.domain.model.Withdrawal;
import org.springframework.stereotype.Repository;

@Repository
class CashMovementPersistenceAdapter implements CashMovementRepository {

  private final JpaRepositories.TopUps topUps;
  private final JpaRepositories.Withdrawals withdrawals;

  CashMovementPersistenceAdapter(
      JpaRepositories.TopUps topUps, JpaRepositories.Withdrawals withdrawals) {
    this.topUps = topUps;
    this.withdrawals = withdrawals;
  }

  @Override
  public TopUp save(TopUp topUp) {
    topUps.save(TopUpEntity.from(topUp));
    return topUp;
  }

  @Override
  public Withdrawal save(Withdrawal withdrawal) {
    withdrawals.save(WithdrawalEntity.from(withdrawal));
    return withdrawal;
  }
}
