package io.github.akuthan.walletledger.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Money entering the platform into a wallet. */
public record TopUp(UUID id, UUID walletId, Money amount, Instant createdAt) {}
