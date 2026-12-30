package io.github.akuthan.walletledger.application.service;

import io.github.akuthan.walletledger.application.exception.ApplicationException;
import io.github.akuthan.walletledger.application.model.IdempotencyState;
import io.github.akuthan.walletledger.application.model.TransferResult;
import io.github.akuthan.walletledger.application.port.in.TransferCommand;
import io.github.akuthan.walletledger.application.port.in.TransferUseCase;
import io.github.akuthan.walletledger.application.port.out.IdempotencyStore;
import io.github.akuthan.walletledger.application.port.out.TransferRepository;
import io.github.akuthan.walletledger.application.port.out.WalletMetrics;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.Transfer;
import io.github.akuthan.walletledger.domain.model.TransferState;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Orchestrates a transfer around the transactional {@link TransferExecutor}: claims the idempotency
 * key, replays earlier results and records metrics. It is intentionally not transactional itself,
 * so the key is completed only after the database transaction has committed.
 */
@Service
public class TransferService implements TransferUseCase {

  private final TransferExecutor executor;
  private final TransferRepository transfers;
  private final IdempotencyStore idempotency;
  private final WalletMetrics metrics;

  public TransferService(
      TransferExecutor executor,
      TransferRepository transfers,
      IdempotencyStore idempotency,
      WalletMetrics metrics) {
    this.executor = executor;
    this.transfers = transfers;
    this.idempotency = idempotency;
    this.metrics = metrics;
  }

  @Override
  public TransferResult transfer(TransferCommand command) {
    UUID customerId =
        command
            .actor()
            .customerId()
            .orElseThrow(
                () -> new ApplicationException.Forbidden("Only customers can initiate transfers"));
    String key = command.idempotencyKey();

    return switch (idempotency.begin(customerId, key)) {
      case IdempotencyState.Completed completed ->
          replay(
              command,
              transfers
                  .findById(completed.transferId())
                  .orElseThrow(
                      () -> new ApplicationException.NotFound("Transfer", completed.transferId())));
      case IdempotencyState.InProgress ignored ->
          throw new ApplicationException.RequestInProgress(key);
      case IdempotencyState.Acquired ignored -> executeOnce(customerId, command);
    };
  }

  private TransferResult executeOnce(UUID customerId, TransferCommand command) {
    String key = command.idempotencyKey();

    // The key store is a cache with a TTL; the transfer table is the durable record.
    Optional<Transfer> earlier = transfers.findByIdempotencyKey(customerId, key);
    if (earlier.isPresent()) {
      idempotency.complete(customerId, key, earlier.get().id());
      return replay(command, earlier.get());
    }

    Transfer transfer;
    long startedAt = System.nanoTime();
    try {
      transfer = executor.execute(customerId, command);
    } catch (DataIntegrityViolationException e) {
      // Lost a race on the unique (customer, key) constraint: the other request won.
      idempotency.release(customerId, key);
      Transfer winner = transfers.findByIdempotencyKey(customerId, key).orElseThrow(() -> e);
      return replay(command, winner);
    } catch (RuntimeException e) {
      idempotency.release(customerId, key);
      throw e;
    }
    idempotency.complete(customerId, key, transfer.id());
    record(transfer, Duration.ofNanos(System.nanoTime() - startedAt));
    return new TransferResult(transfer, false);
  }

  private TransferResult replay(TransferCommand command, Transfer original) {
    if (!command.describes(original)) {
      throw new ApplicationException.IdempotencyKeyReuse(command.idempotencyKey());
    }
    metrics.transferReplayed();
    return new TransferResult(original, true);
  }

  private void record(Transfer transfer, Duration duration) {
    if (transfer.state() instanceof TransferState.Failed failed) {
      metrics.transferFailed(transfer.amount().currency(), failed.reason());
    } else {
      metrics.transferCompleted(transfer.amount().currency(), duration);
    }
  }

  @Override
  public Transfer get(Actor actor, UUID transferId) {
    Transfer transfer =
        transfers
            .findById(transferId)
            .orElseThrow(() -> new ApplicationException.NotFound("Transfer", transferId));
    if (!actor.canView(transfer.initiatorCustomerId())) {
      throw new ApplicationException.Forbidden("You can only access your own transfers");
    }
    return transfer;
  }

  @Override
  public Transfer reverse(Actor actor, UUID transferId) {
    Transfer reversed = executor.reverse(actor, transferId);
    metrics.transferReversed(reversed.amount().currency());
    return reversed;
  }
}
