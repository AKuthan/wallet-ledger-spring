package io.github.akuthan.walletledger.application.service;

import io.github.akuthan.walletledger.application.exception.ApplicationException;
import io.github.akuthan.walletledger.application.port.in.CustomerUseCase;
import io.github.akuthan.walletledger.application.port.out.CustomerRepository;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.Customer;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService implements CustomerUseCase {

  private final CustomerRepository customers;
  private final Clock clock;

  public CustomerService(CustomerRepository customers, Clock clock) {
    this.customers = customers;
    this.clock = clock;
  }

  @Override
  @Transactional
  public Customer register(String fullName, String email) {
    Customer customer = new Customer(UUID.randomUUID(), fullName.trim(), email, clock.instant());
    if (customers.existsByEmail(customer.email())) {
      throw new ApplicationException.Conflict("A customer with this email already exists");
    }
    return customers.save(customer);
  }

  @Override
  @Transactional(readOnly = true)
  public Customer get(Actor actor, UUID customerId) {
    if (!actor.canView(customerId)) {
      throw new ApplicationException.Forbidden("You can only access your own customer record");
    }
    return customers
        .findById(customerId)
        .orElseThrow(() -> new ApplicationException.NotFound("Customer", customerId));
  }
}
