package io.github.akuthan.walletledger.adapters.observability;

import io.github.akuthan.walletledger.application.port.out.WalletMetrics;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.TransferFailureReason;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

@Component
class MicrometerWalletMetrics implements WalletMetrics {

  private static final String TRANSFERS = "wallet.transfers";

  private final MeterRegistry registry;
  private final AtomicInteger lastMismatchCount = new AtomicInteger();

  MicrometerWalletMetrics(MeterRegistry registry) {
    this.registry = registry;
    Gauge.builder("wallet.reconciliation.mismatches", lastMismatchCount, AtomicInteger::get)
        .description("Mismatches found by the most recent reconciliation run")
        .register(registry);
  }

  @Override
  public void transferCompleted(CurrencyCode currency, Duration duration) {
    transfers("completed", currency.name(), "none").increment();
    Timer.builder("wallet.transfer.duration")
        .description("Time to execute a transfer, including lock waits")
        .tag("currency", currency.name())
        .register(registry)
        .record(duration);
  }

  @Override
  public void transferFailed(CurrencyCode currency, TransferFailureReason reason) {
    transfers("failed", currency.name(), reason.name()).increment();
  }

  @Override
  public void transferReplayed() {
    Counter.builder("wallet.transfers.replayed")
        .description("Requests answered from an earlier result via the idempotency key")
        .register(registry)
        .increment();
  }

  @Override
  public void transferReversed(CurrencyCode currency) {
    transfers("reversed", currency.name(), "none").increment();
  }

  @Override
  public void reconciliationFinished(int mismatchCount) {
    lastMismatchCount.set(mismatchCount);
    registry.counter("wallet.reconciliation.runs").increment();
  }

  private Counter transfers(String outcome, String currency, String reason) {
    return Counter.builder(TRANSFERS)
        .description("Transfers by outcome")
        .tag("outcome", outcome)
        .tag("currency", currency)
        .tag("reason", reason)
        .register(registry);
  }
}
