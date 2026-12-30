package io.github.akuthan.walletledger.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.akuthan.walletledger.domain.exception.DomainException;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Money;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

  @Test
  void normalizesAmountToTheCurrencyScale() {
    Money money = new Money(new BigDecimal("10"), CurrencyCode.EUR);

    assertThat(money.amount()).isEqualTo(new BigDecimal("10.00"));
    assertThat(money).isEqualTo(Money.of("10.0", CurrencyCode.EUR));
  }

  @Test
  void rejectsMoreFractionDigitsThanTheCurrencyAllows() {
    assertThatThrownBy(() -> Money.of("10.001", CurrencyCode.TRY))
        .isInstanceOf(DomainException.InvalidMoney.class);
  }

  @Test
  void addsAndSubtractsExactly() {
    Money a = Money.of("0.10", CurrencyCode.USD);
    Money b = Money.of("0.20", CurrencyCode.USD);

    assertThat(a.plus(b)).isEqualTo(Money.of("0.30", CurrencyCode.USD));
    assertThat(a.minus(b)).isEqualTo(Money.of("-0.10", CurrencyCode.USD));
    assertThat(a.minus(b).signum()).isNegative();
  }

  @Test
  void refusesToMixCurrencies() {
    Money eur = Money.of("1.00", CurrencyCode.EUR);
    Money usd = Money.of("1.00", CurrencyCode.USD);

    assertThatThrownBy(() -> eur.plus(usd)).isInstanceOf(DomainException.CurrencyMismatch.class);
    assertThatThrownBy(() -> eur.isGreaterThan(usd))
        .isInstanceOf(DomainException.CurrencyMismatch.class);
  }
}
