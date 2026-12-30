package io.github.akuthan.walletledger.application.port.in;

import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.Customer;
import java.util.UUID;

public interface CustomerUseCase {

  Customer register(String fullName, String email);

  Customer get(Actor actor, UUID customerId);
}
