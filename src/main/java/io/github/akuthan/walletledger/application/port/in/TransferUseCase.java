package io.github.akuthan.walletledger.application.port.in;

import io.github.akuthan.walletledger.application.model.TransferResult;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.Transfer;
import java.util.UUID;

public interface TransferUseCase {

  /** Executes the transfer at most once per (customer, idempotency key). */
  TransferResult transfer(TransferCommand command);

  Transfer get(Actor actor, UUID transferId);

  /** Reverses a completed transfer by posting compensating ledger entries. */
  Transfer reverse(Actor actor, UUID transferId);
}
