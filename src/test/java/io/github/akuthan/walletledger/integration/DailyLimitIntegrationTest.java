package io.github.akuthan.walletledger.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.integration.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

/** The test profile limits a customer to 5000.00 EUR of outgoing transfers per day. */
class DailyLimitIntegrationTest extends AbstractIntegrationTest {

  @Test
  void transfersBeyondTheDailyAmountLimitAreRejected() throws Exception {
    Customer alice = fixtures.customer();
    Wallet source = fixtures.fundedWallet(alice, "10000.00", CurrencyCode.EUR);
    Wallet target = fixtures.wallet(fixtures.customer(), CurrencyCode.EUR);
    String token = fixtures.tokenFor(alice);

    postTransfer(token, newKey(), source.id(), target.id(), "3000.00")
        .andExpect(status().isCreated());

    postTransfer(token, newKey(), source.id(), target.id(), "2000.01")
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("transfer-rejected"))
        .andExpect(jsonPath("$.reason").value("DAILY_AMOUNT_LIMIT_EXCEEDED"));

    // Rejected attempts do not count; the remaining allowance can still be used exactly.
    postTransfer(token, newKey(), source.id(), target.id(), "2000.00")
        .andExpect(status().isCreated());

    postTransfer(token, newKey(), source.id(), target.id(), "0.01")
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.reason").value("DAILY_AMOUNT_LIMIT_EXCEEDED"));

    assertThat(fixtures.balance(source)).isEqualByComparingTo("5000.00");
    assertThat(fixtures.balance(target)).isEqualByComparingTo("5000.00");
  }

  @Test
  void limitsArePerCustomer() throws Exception {
    Customer alice = fixtures.customer();
    Customer bob = fixtures.customer();
    Wallet aliceWallet = fixtures.fundedWallet(alice, "6000.00", CurrencyCode.EUR);
    Wallet bobWallet = fixtures.fundedWallet(bob, "6000.00", CurrencyCode.EUR);

    postTransfer(fixtures.tokenFor(alice), newKey(), aliceWallet.id(), bobWallet.id(), "5000.00")
        .andExpect(status().isCreated());
    postTransfer(fixtures.tokenFor(bob), newKey(), bobWallet.id(), aliceWallet.id(), "5000.00")
        .andExpect(status().isCreated());
  }
}
