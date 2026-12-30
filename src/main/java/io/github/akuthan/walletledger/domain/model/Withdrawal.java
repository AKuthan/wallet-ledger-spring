package io.github.akuthan.walletledger.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Money leaving the platform from a wallet. */
public record Withdrawal(UUID id, UUID walletId, Money amount, Instant createdAt) {}
