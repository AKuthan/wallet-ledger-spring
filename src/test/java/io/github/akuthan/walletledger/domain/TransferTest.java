package io.github.akuthan.walletledger.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.akuthan.walletledger.domain.exception.DomainException;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Transfer;
import io.github.akuthan.walletledger.domain.model.TransferFailureReason;
import io.github.akuthan.walletledger.domain.model.TransferState;
import io.github.akuthan.walletledger.domain.model.TransferStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferTest {

  private static final Instant NOW = Instant.parse("2025-01-15T10:00:00Z");

  private final Transfer pending =
      Transfer.initiate(
          UUID.randomUUID(),
          UUID.randomUUID(),
          UUID.randomUUID(),
          UUID.randomUUID(),
          Money.of("25.00", CurrencyCode.TRY),
          "key-1",
          NOW);

  @Test
  void pendingTransferCanCompleteAndThenBeReversed() {
    Transfer completed = pending.complete(NOW.plusSeconds(1));
    Transfer reversed = completed.reverse(NOW.plusSeconds(2));

    assertThat(pending.status()).isEqualTo(TransferStatus.PENDING);
    assertThat(completed.status()).isEqualTo(TransferStatus.COMPLETED);
    assertThat(reversed.state())
        .isEqualTo(new TransferState.Reversed(NOW.plusSeconds(1), NOW.plusSeconds(2)));
  }

  @Test
  void pendingTransferCanFailWithAReason() {
    Transfer failed = pending.fail(TransferFailureReason.INSUFFICIENT_FUNDS);

    assertThat(failed.state())
        .isEqualTo(new TransferState.Failed(TransferFailureReason.INSUFFICIENT_FUNDS));
  }

  @Test
  void illegalTransitionsAreRejected() {
    Transfer completed = pending.complete(NOW);
    Transfer failed = pending.fail(TransferFailureReason.INSUFFICIENT_FUNDS);
    Transfer reversed = completed.reverse(NOW);

    assertThatThrownBy(() -> pending.reverse(NOW))
        .isInstanceOf(DomainException.IllegalTransferState.class);
    assertThatThrownBy(() -> failed.reverse(NOW))
        .isInstanceOf(DomainException.IllegalTransferState.class);
    assertThatThrownBy(() -> reversed.reverse(NOW))
        .isInstanceOf(DomainException.IllegalTransferState.class);
    assertThatThrownBy(() -> completed.complete(NOW))
        .isInstanceOf(DomainException.IllegalTransferState.class);
  }

  @Test
  void sourceAndTargetMustDiffer() {
    UUID wallet = UUID.randomUUID();

    assertThatThrownBy(
            () ->
                Transfer.initiate(
                    UUID.randomUUID(),
                    UUID.randomUUID(),
                    wallet,
                    wallet,
                    Money.of("1.00", CurrencyCode.TRY),
                    "key",
                    NOW))
        .isInstanceOf(DomainException.InvalidMoney.class);
  }
}
