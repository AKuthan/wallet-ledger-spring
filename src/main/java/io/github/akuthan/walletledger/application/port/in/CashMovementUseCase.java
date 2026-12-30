package io.github.akuthan.walletledger.application.port.in;

import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.TopUp;
import io.github.akuthan.walletledger.domain.model.Withdrawal;
import java.util.UUID;

/** Money entering (top-up) or leaving (withdrawal) the platform. */
public interface CashMovementUseCase {

  TopUp topUp(Actor actor, UUID walletId, Money amount);

  Withdrawal withdraw(Actor actor, UUID walletId, Money amount);
}
