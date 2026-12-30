package io.github.akuthan.walletledger.adapters.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.TransferFailureReason;
import io.github.akuthan.walletledger.domain.model.TransferStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransferResponse(
    UUID id,
    UUID sourceWalletId,
    UUID targetWalletId,
    BigDecimal amount,
    CurrencyCode currency,
    TransferStatus status,
    TransferFailureReason failureReason,
    Instant createdAt,
    Instant completedAt,
    Instant reversedAt) {}
