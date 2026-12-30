package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.domain.model.Customer;
import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository {

  Customer save(Customer customer);

  Optional<Customer> findById(UUID id);

  boolean existsByEmail(String email);

  /** Loads the customer and holds a row lock until the surrounding transaction ends. */
  Optional<Customer> findByIdForUpdate(UUID id);
}
