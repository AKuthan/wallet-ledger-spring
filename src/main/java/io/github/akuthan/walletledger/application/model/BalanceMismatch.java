package io.github.akuthan.walletledger.application.model;

import java.math.BigDecimal;
import java.util.UUID;

public record BalanceMismatch(UUID walletId, BigDecimal storedBalance, BigDecimal ledgerBalance) {}
