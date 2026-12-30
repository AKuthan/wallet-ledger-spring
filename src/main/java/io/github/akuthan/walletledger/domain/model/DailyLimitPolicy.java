package io.github.akuthan.walletledger.domain.model;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

/**
 * Daily outgoing-transfer limits for a customer: a maximum number of completed transfers and a
 * maximum total amount per currency. A currency without a configured amount limit is unlimited.
 */
public record DailyLimitPolicy(long maxCount, Map<CurrencyCode, BigDecimal> maxAmounts) {

  public DailyLimitPolicy {
    maxAmounts = Map.copyOf(maxAmounts);
  }

  /**
   * @param amount the transfer being attempted
   * @param completedToday total already transferred today in the same currency
   * @param countToday number of transfers already completed today
   * @return the reason the transfer must be rejected, or empty if it is within the limits
   */
  public Optional<TransferFailureReason> evaluate(
      Money amount, Money completedToday, long countToday) {
    if (countToday >= maxCount) {
      return Optional.of(TransferFailureReason.DAILY_COUNT_LIMIT_EXCEEDED);
    }
    BigDecimal maxAmount = maxAmounts.get(amount.currency());
    if (maxAmount != null && completedToday.plus(amount).amount().compareTo(maxAmount) > 0) {
      return Optional.of(TransferFailureReason.DAILY_AMOUNT_LIMIT_EXCEEDED);
    }
    return Optional.empty();
  }
}
