package io.github.akuthan.walletledger.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.akuthan.walletledger.application.exception.ApplicationException;
import io.github.akuthan.walletledger.application.model.IdempotencyState;
import io.github.akuthan.walletledger.application.model.TransferResult;
import io.github.akuthan.walletledger.application.port.in.TransferCommand;
import io.github.akuthan.walletledger.application.port.out.IdempotencyStore;
import io.github.akuthan.walletledger.application.port.out.TransferRepository;
import io.github.akuthan.walletledger.application.port.out.WalletMetrics;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.application.service.TransferExecutor;
import io.github.akuthan.walletledger.application.service.TransferService;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Transfer;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Idempotency orchestration around the transactional executor, with all ports mocked. */
@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

  private static final Instant NOW = Instant.parse("2025-01-15T10:00:00Z");
  private static final String KEY = "key-123";

  @Mock private TransferExecutor executor;
  @Mock private TransferRepository transfers;
  @Mock private IdempotencyStore idempotency;
  @Mock private WalletMetrics metrics;
  @InjectMocks private TransferService service;

  private final UUID customerId = UUID.randomUUID();
  private final UUID source = UUID.randomUUID();
  private final UUID target = UUID.randomUUID();
  private final Money amount = Money.of("40.00", CurrencyCode.EUR);
  private final TransferCommand command =
      new TransferCommand(Actor.customer(customerId), KEY, source, target, amount);
  private final Transfer completed =
      Transfer.initiate(UUID.randomUUID(), customerId, source, target, amount, KEY, NOW)
          .complete(NOW);

  @Test
  void firstRequestExecutesAndStoresTheResultUnderTheKey() {
    when(idempotency.begin(customerId, KEY)).thenReturn(new IdempotencyState.Acquired());
    when(transfers.findByIdempotencyKey(customerId, KEY)).thenReturn(Optional.empty());
    when(executor.execute(customerId, command)).thenReturn(completed);

    TransferResult result = service.transfer(command);

    assertThat(result).isEqualTo(new TransferResult(completed, false));
    verify(idempotency).complete(customerId, KEY, completed.id());
  }

  @Test
  void repeatedRequestReturnsTheOriginalResultWithoutExecutingAgain() {
    when(idempotency.begin(customerId, KEY))
        .thenReturn(new IdempotencyState.Completed(completed.id()));
    when(transfers.findById(completed.id())).thenReturn(Optional.of(completed));

    TransferResult result = service.transfer(command);

    assertThat(result).isEqualTo(new TransferResult(completed, true));
    verify(executor, never()).execute(any(), any());
    verify(metrics).transferReplayed();
  }

  @Test
  void replayFallsBackToTheDatabaseWhenTheKeyExpiredInRedis() {
    when(idempotency.begin(customerId, KEY)).thenReturn(new IdempotencyState.Acquired());
    when(transfers.findByIdempotencyKey(customerId, KEY)).thenReturn(Optional.of(completed));

    TransferResult result = service.transfer(command);

    assertThat(result.replayed()).isTrue();
    verify(executor, never()).execute(any(), any());
    verify(idempotency).complete(customerId, KEY, completed.id());
  }

  @Test
  void sameKeyWithADifferentPayloadIsRejected() {
    TransferCommand different =
        new TransferCommand(
            Actor.customer(customerId), KEY, source, target, Money.of("41.00", CurrencyCode.EUR));
    when(idempotency.begin(customerId, KEY))
        .thenReturn(new IdempotencyState.Completed(completed.id()));
    when(transfers.findById(completed.id())).thenReturn(Optional.of(completed));

    assertThatThrownBy(() -> service.transfer(different))
        .isInstanceOf(ApplicationException.IdempotencyKeyReuse.class);
    verify(executor, never()).execute(any(), any());
  }

  @Test
  void requestInFlightWithTheSameKeyIsRejected() {
    when(idempotency.begin(customerId, KEY)).thenReturn(new IdempotencyState.InProgress());

    assertThatThrownBy(() -> service.transfer(command))
        .isInstanceOf(ApplicationException.RequestInProgress.class);
    verify(executor, never()).execute(any(), any());
  }

  @Test
  void keyIsReleasedWhenExecutionFailsSoTheClientCanRetry() {
    when(idempotency.begin(customerId, KEY)).thenReturn(new IdempotencyState.Acquired());
    when(transfers.findByIdempotencyKey(customerId, KEY)).thenReturn(Optional.empty());
    when(executor.execute(customerId, command))
        .thenThrow(new ApplicationException.NotFound("Wallet", target));

    assertThatThrownBy(() -> service.transfer(command))
        .isInstanceOf(ApplicationException.NotFound.class);
    verify(idempotency).release(customerId, KEY);
    verify(idempotency, never()).complete(any(), any(), any());
  }

  @Test
  void adminsCannotInitiateTransfers() {
    TransferCommand asAdmin = new TransferCommand(Actor.admin("ops"), KEY, source, target, amount);

    assertThatThrownBy(() -> service.transfer(asAdmin))
        .isInstanceOf(ApplicationException.Forbidden.class);
  }
}
