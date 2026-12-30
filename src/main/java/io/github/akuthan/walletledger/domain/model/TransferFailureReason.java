package io.github.akuthan.walletledger.domain.model;

public enum TransferFailureReason {
  INSUFFICIENT_FUNDS,
  DAILY_AMOUNT_LIMIT_EXCEEDED,
  DAILY_COUNT_LIMIT_EXCEEDED
}
