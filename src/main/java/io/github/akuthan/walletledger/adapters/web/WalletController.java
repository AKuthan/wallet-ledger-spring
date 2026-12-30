package io.github.akuthan.walletledger.adapters.web;

import io.github.akuthan.walletledger.adapters.web.dto.HistoryItemResponse;
import io.github.akuthan.walletledger.adapters.web.dto.PageResponse;
import io.github.akuthan.walletledger.adapters.web.dto.StatementResponse;
import io.github.akuthan.walletledger.adapters.web.dto.WalletResponse;
import io.github.akuthan.walletledger.adapters.web.security.Actors;
import io.github.akuthan.walletledger.application.model.HistoryPage;
import io.github.akuthan.walletledger.application.port.in.WalletUseCase;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wallets")
class WalletController {

  private final WalletUseCase wallets;
  private final WebMapper mapper;
  private final Clock clock;

  WalletController(WalletUseCase wallets, WebMapper mapper, Clock clock) {
    this.wallets = wallets;
    this.mapper = mapper;
    this.clock = clock;
  }

  @GetMapping("/{walletId}")
  WalletResponse get(@PathVariable UUID walletId, JwtAuthenticationToken authentication) {
    return mapper.toResponse(wallets.get(Actors.from(authentication), walletId));
  }

  /** Transaction history, newest first, with cursor pagination. */
  @GetMapping("/{walletId}/transactions")
  PageResponse<HistoryItemResponse> transactions(
      @PathVariable UUID walletId,
      @RequestParam(required = false) String cursor,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit,
      JwtAuthenticationToken authentication) {
    HistoryPage page =
        wallets.history(Actors.from(authentication), walletId, Cursor.decode(cursor), limit);
    return new PageResponse<>(
        page.items().stream().map(mapper::toResponse).toList(),
        page.nextCursor().map(Cursor::encode).orElse(null));
  }

  /** Daily statements from the Kafka-fed read model (eventually consistent). */
  @GetMapping("/{walletId}/statements")
  List<StatementResponse> statements(
      @PathVariable UUID walletId,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
      JwtAuthenticationToken authentication) {
    LocalDate end = to != null ? to : LocalDate.now(clock);
    LocalDate start = from != null ? from : end.minusDays(30);
    return wallets.statements(Actors.from(authentication), walletId, start, end).stream()
        .map(mapper::toResponse)
        .toList();
  }
}
