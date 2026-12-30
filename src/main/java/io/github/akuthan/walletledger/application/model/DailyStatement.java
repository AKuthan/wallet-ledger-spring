package io.github.akuthan.walletledger.application.model;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Read model: what moved in and out of a wallet on one UTC day. */
public record DailyStatement(
    UUID walletId,
    LocalDate date,
    CurrencyCode currency,
    BigDecimal totalIn,
    BigDecimal totalOut,
    int transactionCount) {}
