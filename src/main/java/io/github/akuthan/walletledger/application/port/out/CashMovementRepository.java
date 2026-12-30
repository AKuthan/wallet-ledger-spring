package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.domain.model.TopUp;
import io.github.akuthan.walletledger.domain.model.Withdrawal;

public interface CashMovementRepository {

  TopUp save(TopUp topUp);

  Withdrawal save(Withdrawal withdrawal);
}
