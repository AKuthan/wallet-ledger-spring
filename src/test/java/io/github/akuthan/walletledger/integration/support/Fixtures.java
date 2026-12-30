package io.github.akuthan.walletledger.integration.support;

import io.github.akuthan.walletledger.adapters.web.security.DevTokenIssuer;
import io.github.akuthan.walletledger.application.port.in.CashMovementUseCase;
import io.github.akuthan.walletledger.application.port.in.CustomerUseCase;
import io.github.akuthan.walletledger.application.port.in.WalletUseCase;
import io.github.akuthan.walletledger.application.port.out.IdempotencyStore;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.application.security.Role;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.Money;
import io.github.akuthan.walletledger.domain.model.Wallet;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Creates test data through the real use cases, so fixtures obey the same rules as production. */
@Component
public class Fixtures {

  private final CustomerUseCase customers;
  private final WalletUseCase wallets;
  private final CashMovementUseCase cashMovements;
  private final DevTokenIssuer tokens;
  private final IdempotencyStore idempotency;

  public Fixtures(
      CustomerUseCase customers,
      WalletUseCase wallets,
      CashMovementUseCase cashMovements,
      DevTokenIssuer tokens,
      IdempotencyStore idempotency) {
    this.customers = customers;
    this.wallets = wallets;
    this.cashMovements = cashMovements;
    this.tokens = tokens;
    this.idempotency = idempotency;
  }

  public Customer customer() {
    return customers.register("Test Customer", "user-" + UUID.randomUUID() + "@example.test");
  }

  public Wallet wallet(Customer owner, CurrencyCode currency) {
    return wallets.open(Actor.customer(owner.id()), owner.id(), currency);
  }

  public Wallet fundedWallet(Customer owner, String amount, CurrencyCode currency) {
    Wallet wallet = wallet(owner, currency);
    topUp(wallet, amount);
    return wallet;
  }

  public void topUp(Wallet wallet, String amount) {
    cashMovements.topUp(
        Actor.customer(wallet.customerId()), wallet.id(), Money.of(amount, wallet.currency()));
  }

  public BigDecimal balance(Wallet wallet) {
    return wallets.get(Actor.admin("test-admin"), wallet.id()).balance().amount();
  }

  /** Simulates the Redis entry for an idempotency key expiring. */
  public void forgetIdempotencyKey(Customer customer, String key) {
    idempotency.release(customer.id(), key);
  }

  public String tokenFor(Customer customer) {
    return "Bearer " + tokens.issue(customer.id().toString(), Set.of(Role.CUSTOMER));
  }

  public String adminToken() {
    return "Bearer " + tokens.issue("test-admin", Set.of(Role.ADMIN));
  }
}
