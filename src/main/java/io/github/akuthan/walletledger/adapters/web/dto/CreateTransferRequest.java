package io.github.akuthan.walletledger.adapters.web.dto;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Money;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.UUID;

public record CreateTransferRequest(
    @NotNull UUID sourceWalletId,
    @NotNull UUID targetWalletId,
    @NotNull @Positive @Digits(integer = 15, fraction = 2) BigDecimal amount,
    @NotNull CurrencyCode currency) {

  public Money money() {
    return new Money(amount, currency);
  }
}
