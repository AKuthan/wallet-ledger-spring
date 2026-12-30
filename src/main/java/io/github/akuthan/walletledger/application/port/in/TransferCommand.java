package io.github.akuthan.walletledger.application.port.in;

import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Transfer;
import java.util.UUID;

public record TransferCommand(
    Actor actor, String idempotencyKey, UUID sourceWalletId, UUID targetWalletId, Money amount) {

  /** True when {@code transfer} is the result of an identical earlier request. */
  public boolean describes(Transfer transfer) {
    return transfer.sourceWalletId().equals(sourceWalletId)
        && transfer.targetWalletId().equals(targetWalletId)
        && transfer.amount().equals(amount);
  }
}
