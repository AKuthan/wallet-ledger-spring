package io.github.akuthan.walletledger.adapters.web;

import io.github.akuthan.walletledger.adapters.web.dto.CashMovementRequest;
import io.github.akuthan.walletledger.adapters.web.dto.CashMovementResponse;
import io.github.akuthan.walletledger.adapters.web.security.Actors;
import io.github.akuthan.walletledger.application.port.in.CashMovementUseCase;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class CashMovementController {

  private final CashMovementUseCase cashMovements;
  private final WebMapper mapper;

  CashMovementController(CashMovementUseCase cashMovements, WebMapper mapper) {
    this.cashMovements = cashMovements;
    this.mapper = mapper;
  }

  @PostMapping("/top-ups")
  @ResponseStatus(HttpStatus.CREATED)
  CashMovementResponse topUp(
      @Valid @RequestBody CashMovementRequest request, JwtAuthenticationToken authentication) {
    return mapper.toResponse(
        cashMovements.topUp(Actors.from(authentication), request.walletId(), request.money()));
  }

  @PostMapping("/withdrawals")
  @ResponseStatus(HttpStatus.CREATED)
  CashMovementResponse withdraw(
      @Valid @RequestBody CashMovementRequest request, JwtAuthenticationToken authentication) {
    return mapper.toResponse(
        cashMovements.withdraw(Actors.from(authentication), request.walletId(), request.money()));
  }
}
