package io.github.akuthan.walletledger.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.akuthan.walletledger.domain.exception.DomainException;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Wallet;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WalletTest {

  private final Wallet empty =
      Wallet.open(
          UUID.randomUUID(), UUID.randomUUID(), CurrencyCode.EUR, UUID.randomUUID(), Instant.now());

  @Test
  void creditAndDebitReturnNewWallets() {
    Wallet funded = empty.credit(Money.of("50.00", CurrencyCode.EUR));
    Wallet spent = funded.debit(Money.of("20.00", CurrencyCode.EUR));

    assertThat(empty.balance()).isEqualTo(Money.zero(CurrencyCode.EUR));
    assertThat(funded.balance()).isEqualTo(Money.of("50.00", CurrencyCode.EUR));
    assertThat(spent.balance()).isEqualTo(Money.of("30.00", CurrencyCode.EUR));
  }

  @Test
  void balanceCanReachZeroButNeverGoBelow() {
    Wallet funded = empty.credit(Money.of("50.00", CurrencyCode.EUR));

    assertThat(funded.debit(Money.of("50.00", CurrencyCode.EUR)).balance().signum()).isZero();
    assertThatThrownBy(() -> funded.debit(Money.of("50.01", CurrencyCode.EUR)))
        .isInstanceOf(DomainException.InsufficientFunds.class);
  }

  @Test
  void rejectsOtherCurrenciesAndNonPositiveAmounts() {
    assertThatThrownBy(() -> empty.credit(Money.of("1.00", CurrencyCode.USD)))
        .isInstanceOf(DomainException.CurrencyMismatch.class);
    assertThatThrownBy(() -> empty.credit(Money.zero(CurrencyCode.EUR)))
        .isInstanceOf(DomainException.InvalidMoney.class);
  }
}
