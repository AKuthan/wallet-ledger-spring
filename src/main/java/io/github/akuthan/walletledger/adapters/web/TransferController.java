package io.github.akuthan.walletledger.adapters.web;

import io.github.akuthan.walletledger.adapters.web.dto.CreateTransferRequest;
import io.github.akuthan.walletledger.adapters.web.dto.TransferResponse;
import io.github.akuthan.walletledger.adapters.web.security.Actors;
import io.github.akuthan.walletledger.application.exception.ApplicationException;
import io.github.akuthan.walletledger.application.model.TransferResult;
import io.github.akuthan.walletledger.application.port.in.TransferCommand;
import io.github.akuthan.walletledger.application.port.in.TransferUseCase;
import io.github.akuthan.walletledger.domain.model.Transfer;
import io.github.akuthan.walletledger.domain.model.TransferState;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transfers")
class TransferController {

  static final String IDEMPOTENCY_KEY = "Idempotency-Key";
  static final String REPLAYED = "Idempotent-Replayed";

  private final TransferUseCase transfers;
  private final WebMapper mapper;

  TransferController(TransferUseCase transfers, WebMapper mapper) {
    this.transfers = transfers;
    this.mapper = mapper;
  }

  /**
   * Creates a transfer. Sending the same {@code Idempotency-Key} again returns the original result
   * (same body, same status for rejections) without moving money a second time.
   */
  @PostMapping
  ResponseEntity<TransferResponse> create(
      @RequestHeader(IDEMPOTENCY_KEY) @NotBlank @Size(max = 100) String idempotencyKey,
      @Valid @RequestBody CreateTransferRequest request,
      JwtAuthenticationToken authentication) {
    TransferResult result =
        transfers.transfer(
            new TransferCommand(
                Actors.from(authentication),
                idempotencyKey,
                request.sourceWalletId(),
                request.targetWalletId(),
                request.money()));
    Transfer transfer = result.transfer();
    if (transfer.state() instanceof TransferState.Failed failed) {
      throw new ApplicationException.TransferRejected(transfer.id(), failed.reason());
    }
    return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
        .header(REPLAYED, Boolean.toString(result.replayed()))
        .body(mapper.toResponse(transfer));
  }

  @GetMapping("/{transferId}")
  TransferResponse get(@PathVariable UUID transferId, JwtAuthenticationToken authentication) {
    return mapper.toResponse(transfers.get(Actors.from(authentication), transferId));
  }

  /** Admin only. Posts compensating ledger entries; the original entries are never touched. */
  @PostMapping("/{transferId}/reversal")
  TransferResponse reverse(@PathVariable UUID transferId, JwtAuthenticationToken authentication) {
    return mapper.toResponse(transfers.reverse(Actors.from(authentication), transferId));
  }
}
