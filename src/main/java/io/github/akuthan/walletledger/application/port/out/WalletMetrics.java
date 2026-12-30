package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.TransferFailureReason;
import java.time.Duration;

public interface WalletMetrics {

  void transferCompleted(CurrencyCode currency, Duration duration);

  void transferFailed(CurrencyCode currency, TransferFailureReason reason);

  void transferReplayed();

  void transferReversed(CurrencyCode currency);

  void reconciliationFinished(int mismatchCount);
}
