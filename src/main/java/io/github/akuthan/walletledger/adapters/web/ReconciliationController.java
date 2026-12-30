package io.github.akuthan.walletledger.adapters.web;

import io.github.akuthan.walletledger.application.model.ReconciliationReport;
import io.github.akuthan.walletledger.application.port.in.ReconciliationUseCase;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lets an administrator trigger the reconciliation check on demand. */
@RestController
@RequestMapping("/api/v1/admin/reconciliation")
class ReconciliationController {

  private final ReconciliationUseCase reconciliation;

  ReconciliationController(ReconciliationUseCase reconciliation) {
    this.reconciliation = reconciliation;
  }

  @PostMapping
  ReconciliationReport run() {
    return reconciliation.reconcile();
  }
}
