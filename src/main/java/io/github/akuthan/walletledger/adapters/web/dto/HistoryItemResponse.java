package io.github.akuthan.walletledger.adapters.web.dto;

import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.EntryDirection;
import io.github.akuthan.walletledger.domain.model.LedgerTransaction;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record HistoryItemResponse(
    UUID entryId,
    UUID transactionId,
    LedgerTransaction.Type type,
    UUID referenceId,
    EntryDirection direction,
    BigDecimal amount,
    CurrencyCode currency,
    Instant createdAt) {}
