package io.github.akuthan.walletledger.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.DailyLimitPolicy;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.TransferFailureReason;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DailyLimitPolicyTest {

  private final DailyLimitPolicy policy =
      new DailyLimitPolicy(3, Map.of(CurrencyCode.EUR, new BigDecimal("1000.00")));

  @Test
  void allowsTransfersUpToExactlyTheAmountLimit() {
    assertThat(policy.evaluate(eur("400.00"), eur("600.00"), 1)).isEmpty();
  }

  @Test
  void rejectsWhenTheAmountLimitWouldBeExceeded() {
    assertThat(policy.evaluate(eur("400.01"), eur("600.00"), 1))
        .contains(TransferFailureReason.DAILY_AMOUNT_LIMIT_EXCEEDED);
  }

  @Test
  void rejectsWhenTheCountLimitIsReached() {
    assertThat(policy.evaluate(eur("1.00"), eur("3.00"), 3))
        .contains(TransferFailureReason.DAILY_COUNT_LIMIT_EXCEEDED);
  }

  @Test
  void currenciesWithoutAConfiguredAmountAreOnlyCountLimited() {
    Money usd = Money.of("999999.00", CurrencyCode.USD);

    assertThat(policy.evaluate(usd, Money.zero(CurrencyCode.USD), 2)).isEmpty();
  }

  private static Money eur(String amount) {
    return Money.of(amount, CurrencyCode.EUR);
  }
}
