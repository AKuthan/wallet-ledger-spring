package io.github.akuthan.walletledger.adapters.scheduling;

import io.github.akuthan.walletledger.application.port.in.ReconciliationUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ReconciliationJob {

  private final ReconciliationUseCase reconciliation;

  ReconciliationJob(ReconciliationUseCase reconciliation) {
    this.reconciliation = reconciliation;
  }

  @Scheduled(cron = "${wallet.reconciliation.cron}")
  public void run() {
    reconciliation.reconcile();
  }
}
