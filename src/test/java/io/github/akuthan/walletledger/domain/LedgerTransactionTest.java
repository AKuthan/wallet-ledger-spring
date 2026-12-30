package io.github.akuthan.walletledger.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.akuthan.walletledger.domain.exception.DomainException;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.EntryDirection;
import io.github.akuthan.walletledger.domain.model.LedgerEntry;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Posting;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The double-entry invariant: a ledger transaction cannot exist unless it balances. */
class LedgerTransactionTest {

  private static final Instant NOW = Instant.parse("2025-01-15T10:00:00Z");
  private static final UUID ACCOUNT_A = UUID.randomUUID();
  private static final UUID ACCOUNT_B = UUID.randomUUID();
  private static final Money TEN = Money.of("10.00", CurrencyCode.EUR);

  @Test
  void balancedPostingsCreateATransaction() {
    LedgerTransaction transaction =
        LedgerTransaction.post(
            LedgerTransaction.Type.TRANSFER,
            UUID.randomUUID(),
            NOW,
            List.of(Posting.debit(ACCOUNT_A, TEN), Posting.credit(ACCOUNT_B, TEN)));

    assertThat(transaction.entries()).hasSize(2);
    assertThat(transaction.totalDebits()).isEqualByComparingTo(transaction.totalCredits());
    assertThat(transaction.entries()).allMatch(e -> e.transactionId().equals(transaction.id()));
  }

  @Test
  void unbalancedPostingsAreRejected() {
    assertThatThrownBy(
            () ->
                LedgerTransaction.post(
                    LedgerTransaction.Type.TRANSFER,
                    UUID.randomUUID(),
                    NOW,
                    List.of(
                        Posting.debit(ACCOUNT_A, TEN),
                        Posting.credit(ACCOUNT_B, Money.of("9.99", CurrencyCode.EUR)))))
        .isInstanceOf(DomainException.UnbalancedTransaction.class);
  }

  @Test
  void aSingleEntryIsRejected() {
    assertThatThrownBy(
            () ->
                LedgerTransaction.post(
                    LedgerTransaction.Type.TOP_UP,
                    UUID.randomUUID(),
                    NOW,
                    List.of(Posting.credit(ACCOUNT_A, TEN))))
        .isInstanceOf(DomainException.UnbalancedTransaction.class);
  }

  @Test
  void mixedCurrenciesAreRejected() {
    assertThatThrownBy(
            () ->
                LedgerTransaction.post(
                    LedgerTransaction.Type.TRANSFER,
                    UUID.randomUUID(),
                    NOW,
                    List.of(
                        Posting.debit(ACCOUNT_A, TEN),
                        Posting.credit(ACCOUNT_B, Money.of("10.00", CurrencyCode.USD)))))
        .isInstanceOf(DomainException.CurrencyMismatch.class);
  }

  @Test
  void splitPostingsBalanceAcrossSeveralEntries() {
    LedgerTransaction transaction =
        LedgerTransaction.post(
            LedgerTransaction.Type.TRANSFER,
            UUID.randomUUID(),
            NOW,
            List.of(
                Posting.debit(ACCOUNT_A, TEN),
                Posting.credit(ACCOUNT_B, Money.of("4.00", CurrencyCode.EUR)),
                Posting.credit(UUID.randomUUID(), Money.of("6.00", CurrencyCode.EUR))));

    assertThat(transaction.totalDebits()).isEqualByComparingTo("10.00");
    assertThat(transaction.totalCredits()).isEqualByComparingTo("10.00");
  }

  @Test
  void reversalFlipsEveryEntryAndLeavesTheOriginalUntouched() {
    LedgerTransaction original =
        LedgerTransaction.post(
            LedgerTransaction.Type.TRANSFER,
            UUID.randomUUID(),
            NOW,
            List.of(Posting.debit(ACCOUNT_A, TEN), Posting.credit(ACCOUNT_B, TEN)));
    List<LedgerEntry> before = original.entries();

    LedgerTransaction reversal = original.reversal(NOW.plusSeconds(60));

    assertThat(reversal.id()).isNotEqualTo(original.id());
    assertThat(reversal.type()).isEqualTo(LedgerTransaction.Type.REVERSAL);
    assertThat(reversal.referenceId()).isEqualTo(original.referenceId());
    assertThat(reversal.entries())
        .extracting(LedgerEntry::accountId, LedgerEntry::direction)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(ACCOUNT_A, EntryDirection.CREDIT),
            org.assertj.core.groups.Tuple.tuple(ACCOUNT_B, EntryDirection.DEBIT));
    assertThat(original.entries()).isEqualTo(before);
  }
}
