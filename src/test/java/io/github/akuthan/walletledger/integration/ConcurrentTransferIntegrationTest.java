package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.akuthan.walletledger.application.exception.ApplicationException;
import io.github.akuthan.walletledger.application.model.TransferResult;
import io.github.akuthan.walletledger.application.port.in.TransferCommand;
import io.github.akuthan.walletledger.application.port.in.TransferUseCase;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.TransferFailureReason;
import io.github.akuthan.walletledger.domain.model.TransferState;
import io.github.akuthan.walletledger.domain.model.TransferStatus;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Proves the locking strategy against a real PostgreSQL with truly parallel transactions. */
class ConcurrentTransferIntegrationTest extends AbstractIntegrationTest {

  @Autowired private TransferUseCase transfers;

  @Test
  void simultaneousTransfersFromOneWalletNeverOverdrawIt() throws Exception {
    Customer alice = fixtures.customer();
    Wallet source = fixtures.fundedWallet(alice, "100.00", CurrencyCode.EUR);
    Wallet target = fixtures.wallet(fixtures.customer(), CurrencyCode.EUR);
    Money thirty = Money.of("30.00", CurrencyCode.EUR);

    // 16 x 30.00 against a balance of 100.00: exactly three can succeed.
    List<TransferResult> results =
        runConcurrently(
            16,
            i ->
                () ->
                    transfers.transfer(
                        new TransferCommand(
                            Actor.customer(alice.id()),
                            newKey(),
                            source.id(),
                            target.id(),
                            thirty)));

    assertThat(results)
        .filteredOn(r -> r.transfer().status() == TransferStatus.COMPLETED)
        .hasSize(3);
    assertThat(results)
        .filteredOn(r -> r.transfer().status() == TransferStatus.FAILED)
        .hasSize(13)
        .allSatisfy(
            r ->
                assertThat(r.transfer().state())
                    .isEqualTo(new TransferState.Failed(TransferFailureReason.INSUFFICIENT_FUNDS)));
    assertThat(fixtures.balance(source)).isEqualByComparingTo("10.00");
    assertThat(fixtures.balance(target)).isEqualByComparingTo("90.00");
    assertThat(ledgerBalance(source)).isEqualByComparingTo("10.00");
    assertThat(ledgerBalance(target)).isEqualByComparingTo("90.00");
  }

  @Test
  void transfersInOppositeDirectionsDoNotDeadlock() throws Exception {
    Customer alice = fixtures.customer();
    Customer bob = fixtures.customer();
    Wallet aliceWallet = fixtures.fundedWallet(alice, "1000.00", CurrencyCode.EUR);
    Wallet bobWallet = fixtures.fundedWallet(bob, "1000.00", CurrencyCode.EUR);
    Money ten = Money.of("10.00", CurrencyCode.EUR);

    // Half the threads send alice -> bob, the other half bob -> alice, all at once. Without a
    // fixed lock order this is the textbook deadlock.
    List<TransferResult> results =
        runConcurrently(
            24,
            i ->
                () ->
                    i % 2 == 0
                        ? transfers.transfer(
                            new TransferCommand(
                                Actor.customer(alice.id()),
                                newKey(),
                                aliceWallet.id(),
                                bobWallet.id(),
                                ten))
                        : transfers.transfer(
                            new TransferCommand(
                                Actor.customer(bob.id()),
                                newKey(),
                                bobWallet.id(),
                                aliceWallet.id(),
                                ten)));

    assertThat(results).allMatch(r -> r.transfer().status() == TransferStatus.COMPLETED);
    assertThat(fixtures.balance(aliceWallet)).isEqualByComparingTo("1000.00");
    assertThat(fixtures.balance(bobWallet)).isEqualByComparingTo("1000.00");
  }

  @Test
  void simultaneousRequestsWithTheSameIdempotencyKeyMoveMoneyOnce() throws Exception {
    Customer alice = fixtures.customer();
    Wallet source = fixtures.fundedWallet(alice, "100.00", CurrencyCode.EUR);
    Wallet target = fixtures.wallet(fixtures.customer(), CurrencyCode.EUR);
    String key = newKey();
    TransferCommand command =
        new TransferCommand(
            Actor.customer(alice.id()),
            key,
            source.id(),
            target.id(),
            Money.of("25.00", CurrencyCode.EUR));

    // Each caller either gets the result or is told the request is still in progress.
    List<String> outcomes =
        runConcurrently(
            12,
            i ->
                () -> {
                  try {
                    TransferResult result = transfers.transfer(command);
                    return result.replayed() ? "replayed" : "executed";
                  } catch (ApplicationException.RequestInProgress e) {
                    return "in-progress";
                  }
                });

    assertThat(outcomes).filteredOn("executed"::equals).hasSize(1);
    assertThat(fixtures.balance(source)).isEqualByComparingTo("75.00");
    assertThat(fixtures.balance(target)).isEqualByComparingTo("25.00");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM transfer WHERE idempotency_key = ?", Integer.class, key))
        .isEqualTo(1);
  }

  /** Runs the tasks on separate threads, released at the same instant by a latch. */
  private static <T> List<T> runConcurrently(int threads, IntFunction<Callable<T>> taskFactory)
      throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(threads);
    CountDownLatch ready = new CountDownLatch(threads);
    CountDownLatch go = new CountDownLatch(1);
    try {
      List<Future<T>> futures = new ArrayList<>();
      for (int i = 0; i < threads; i++) {
        Callable<T> task = taskFactory.apply(i);
        futures.add(
            pool.submit(
                () -> {
                  ready.countDown();
                  go.await();
                  return task.call();
                }));
      }
      assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
      go.countDown();
      List<T> results = new ArrayList<>();
      for (Future<T> future : futures) {
        results.add(future.get(60, TimeUnit.SECONDS));
      }
      return results;
    } finally {
      pool.shutdownNow();
    }
  }

  private BigDecimal ledgerBalance(Wallet wallet) {
    return jdbc.queryForObject(
        """
        SELECT COALESCE(SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE -amount END), 0)
        FROM ledger_entry WHERE account_id = ?
        """,
        BigDecimal.class,
        wallet.ledgerAccountId());
  }
}
