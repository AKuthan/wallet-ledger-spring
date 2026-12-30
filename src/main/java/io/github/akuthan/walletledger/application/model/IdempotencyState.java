package io.github.akuthan.walletledger.application.model;

import java.util.UUID;

/** Outcome of claiming an idempotency key. */
public sealed interface IdempotencyState {

  /** The key was free and now belongs to the caller, who must complete or release it. */
  record Acquired() implements IdempotencyState {}

  /** Another request holds the key and has not finished yet. */
  record InProgress() implements IdempotencyState {}

  /** A previous request with this key finished and produced the given transfer. */
  record Completed(UUID transferId) implements IdempotencyState {}
}
