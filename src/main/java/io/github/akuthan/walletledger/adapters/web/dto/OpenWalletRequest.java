package io.github.akuthan.walletledger.adapters.web.dto;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import jakarta.validation.constraints.NotNull;

public record OpenWalletRequest(@NotNull CurrencyCode currency) {}
