package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.application.model.IdempotencyState;
import java.util.UUID;

/** Fast, shared record of which idempotency keys are in flight or already completed. */
public interface IdempotencyStore {

  IdempotencyState begin(UUID customerId, String idempotencyKey);

  void complete(UUID customerId, String idempotencyKey, UUID transferId);

  void release(UUID customerId, String idempotencyKey);
}
