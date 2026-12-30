package io.github.akuthan.walletledger.application.port.in;

import io.github.akuthan.walletledger.application.model.ReconciliationReport;

public interface ReconciliationUseCase {

  ReconciliationReport reconcile();
}
