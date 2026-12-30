package io.github.akuthan.walletledger.adapters.web;

import io.github.akuthan.walletledger.adapters.web.dto.CashMovementResponse;
import io.github.akuthan.walletledger.adapters.web.dto.CustomerResponse;
import io.github.akuthan.walletledger.adapters.web.dto.HistoryItemResponse;
import io.github.akuthan.walletledger.adapters.web.dto.StatementResponse;
import io.github.akuthan.walletledger.adapters.web.dto.TransferResponse;
import io.github.akuthan.walletledger.adapters.web.dto.WalletResponse;
import io.github.akuthan.walletledger.application.model.DailyStatement;
import io.github.akuthan.walletledger.application.model.HistoryItem;
import io.github.akuthan.walletledger.domain.model.Customer;
import io.github.akuthan.walletledger.domain.model.TopUp;
import io.github.akuthan.walletledger.domain.model.Transfer;
import io.github.akuthan.walletledger.domain.model.TransferState;
import io.github.akuthan.walletledger.domain.model.Wallet;
import io.github.akuthan.walletledger.domain.model.Withdrawal;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Domain to API mapping. MapStruct generates the implementation at compile time. */
@Mapper(componentModel = "spring")
public interface WebMapper {

  CustomerResponse toResponse(Customer customer);

  @Mapping(target = "balance", source = "balance.amount")
  WalletResponse toResponse(Wallet wallet);

  @Mapping(target = "amount", source = "amount.amount")
  @Mapping(target = "currency", source = "amount.currency")
  CashMovementResponse toResponse(TopUp topUp);

  @Mapping(target = "amount", source = "amount.amount")
  @Mapping(target = "currency", source = "amount.currency")
  CashMovementResponse toResponse(Withdrawal withdrawal);

  @Mapping(target = "amount", source = "amount.amount")
  @Mapping(target = "currency", source = "amount.currency")
  HistoryItemResponse toResponse(HistoryItem item);

  StatementResponse toResponse(DailyStatement statement);

  /** Hand-written: flattens the sealed {@link TransferState} into optional response fields. */
  default TransferResponse toResponse(Transfer transfer) {
    return switch (transfer.state()) {
      case TransferState.Pending pending -> response(transfer, null, null, null);
      case TransferState.Completed completed ->
          response(transfer, null, completed.completedAt(), null);
      case TransferState.Failed failed -> response(transfer, failed.reason(), null, null);
      case TransferState.Reversed reversed ->
          response(transfer, null, reversed.completedAt(), reversed.reversedAt());
    };
  }

  private static TransferResponse response(
      Transfer transfer,
      io.github.akuthan.walletledger.domain.model.TransferFailureReason failureReason,
      java.time.Instant completedAt,
      java.time.Instant reversedAt) {
    return new TransferResponse(
        transfer.id(),
        transfer.sourceWalletId(),
        transfer.targetWalletId(),
        transfer.amount().amount(),
        transfer.amount().currency(),
        transfer.status(),
        failureReason,
        transfer.createdAt(),
        completedAt,
        reversedAt);
  }
}
