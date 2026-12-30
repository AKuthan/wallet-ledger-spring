package io.github.akuthan.walletledger.adapters.web;

import io.github.akuthan.walletledger.adapters.web.dto.CreateCustomerRequest;
import io.github.akuthan.walletledger.adapters.web.dto.CustomerResponse;
import io.github.akuthan.walletledger.adapters.web.dto.OpenWalletRequest;
import io.github.akuthan.walletledger.adapters.web.dto.WalletResponse;
import io.github.akuthan.walletledger.adapters.web.security.Actors;
import io.github.akuthan.walletledger.application.port.in.CustomerUseCase;
import io.github.akuthan.walletledger.application.port.in.WalletUseCase;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
class CustomerController {

  private final CustomerUseCase customers;
  private final WalletUseCase wallets;
  private final WebMapper mapper;

  CustomerController(CustomerUseCase customers, WalletUseCase wallets, WebMapper mapper) {
    this.customers = customers;
    this.wallets = wallets;
    this.mapper = mapper;
  }

  /** Admin only (enforced in the security configuration). */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  CustomerResponse register(@Valid @RequestBody CreateCustomerRequest request) {
    return mapper.toResponse(customers.register(request.fullName(), request.email()));
  }

  @GetMapping("/{customerId}")
  CustomerResponse get(@PathVariable UUID customerId, JwtAuthenticationToken authentication) {
    return mapper.toResponse(customers.get(Actors.from(authentication), customerId));
  }

  @PostMapping("/{customerId}/wallets")
  @ResponseStatus(HttpStatus.CREATED)
  WalletResponse openWallet(
      @PathVariable UUID customerId,
      @Valid @RequestBody OpenWalletRequest request,
      JwtAuthenticationToken authentication) {
    return mapper.toResponse(
        wallets.open(Actors.from(authentication), customerId, request.currency()));
  }

  @GetMapping("/{customerId}/wallets")
  List<WalletResponse> listWallets(
      @PathVariable UUID customerId, JwtAuthenticationToken authentication) {
    return wallets.listForCustomer(Actors.from(authentication), customerId).stream()
        .map(mapper::toResponse)
        .toList();
  }
}
