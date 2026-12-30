package io.github.akuthan.walletledger.adapters.web.dto;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CashMovementResponse(
    UUID id, UUID walletId, BigDecimal amount, CurrencyCode currency, Instant createdAt) {}
