package io.github.akuthan.walletledger.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Customer(UUID id, String fullName, String email, Instant createdAt) {

  public Customer {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(fullName, "fullName");
    Objects.requireNonNull(email, "email");
    Objects.requireNonNull(createdAt, "createdAt");
    email = email.trim().toLowerCase(java.util.Locale.ROOT);
  }
}
