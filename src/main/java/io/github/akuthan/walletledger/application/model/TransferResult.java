package io.github.akuthan.walletledger.application.model;

import io.github.akuthan.walletledger.domain.model.Transfer;

/**
 * @param replayed true when the idempotency key had been seen before and the original result is
 *     being returned without moving money again
 */
public record TransferResult(Transfer transfer, boolean replayed) {}
