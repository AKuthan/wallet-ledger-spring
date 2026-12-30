package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.domain.model.Customer;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customer")
class CustomerEntity {

  @Id private UUID id;

  @Column(name = "full_name", nullable = false)
  private String fullName;

  @Column(nullable = false)
  private String email;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected CustomerEntity() {}

  static CustomerEntity from(Customer customer) {
    CustomerEntity entity = new CustomerEntity();
    entity.id = customer.id();
    entity.fullName = customer.fullName();
    entity.email = customer.email();
    entity.createdAt = customer.createdAt();
    return entity;
  }

  Customer toDomain() {
    return new Customer(id, fullName, email, createdAt);
  }
}
