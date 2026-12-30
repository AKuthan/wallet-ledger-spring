package io.github.akuthan.walletledger.application.security;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The authenticated caller of a use case. Use cases receive it explicitly so that ownership rules
 * live in the application layer rather than in web annotations.
 */
public record Actor(String subject, Set<Role> roles) {

  public Actor {
    roles = Set.copyOf(roles);
  }

  public static Actor customer(UUID customerId) {
    return new Actor(customerId.toString(), Set.of(Role.CUSTOMER));
  }

  public static Actor admin(String subject) {
    return new Actor(subject, Set.of(Role.ADMIN));
  }

  public boolean isAdmin() {
    return roles.contains(Role.ADMIN);
  }

  /** The customer this actor acts as, if the subject is a customer id. */
  public Optional<UUID> customerId() {
    if (!roles.contains(Role.CUSTOMER)) {
      return Optional.empty();
    }
    try {
      return Optional.of(UUID.fromString(subject));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  public boolean owns(UUID ownerCustomerId) {
    return customerId().filter(ownerCustomerId::equals).isPresent();
  }

  /** Admins can read everything; customers only what they own. */
  public boolean canView(UUID ownerCustomerId) {
    return isAdmin() || owns(ownerCustomerId);
  }
}
