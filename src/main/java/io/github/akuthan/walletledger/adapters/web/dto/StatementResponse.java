package io.github.akuthan.walletledger.adapters.web.dto;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record StatementResponse(
    UUID walletId,
    LocalDate date,
    CurrencyCode currency,
    BigDecimal totalIn,
    BigDecimal totalOut,
    int transactionCount) {}
