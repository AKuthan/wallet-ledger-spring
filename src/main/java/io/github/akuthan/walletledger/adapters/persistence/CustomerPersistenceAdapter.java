package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.application.port.out.CustomerRepository;
import io.github.akuthan.walletledger.domain.model.Customer;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class CustomerPersistenceAdapter implements CustomerRepository {

  private final JpaRepositories.Customers customers;

  CustomerPersistenceAdapter(JpaRepositories.Customers customers) {
    this.customers = customers;
  }

  @Override
  public Customer save(Customer customer) {
    return customers.save(CustomerEntity.from(customer)).toDomain();
  }

  @Override
  public Optional<Customer> findById(UUID id) {
    return customers.findById(id).map(CustomerEntity::toDomain);
  }

  @Override
  public boolean existsByEmail(String email) {
    return customers.existsByEmail(email);
  }

  @Override
  public Optional<Customer> findByIdForUpdate(UUID id) {
    return customers.findByIdForUpdate(id).map(CustomerEntity::toDomain);
  }
}
