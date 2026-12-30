package io.github.akuthan.walletledger.application.port.in;

import io.github.akuthan.walletledger.application.model.DailyStatement;
import io.github.akuthan.walletledger.application.model.HistoryPage;
import io.github.akuthan.walletledger.application.security.Actor;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Wallet;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletUseCase {

  Wallet open(Actor actor, UUID customerId, CurrencyCode currency);

  Wallet get(Actor actor, UUID walletId);

  List<Wallet> listForCustomer(Actor actor, UUID customerId);

  /**
   * @param cursor sequence returned as {@code nextCursor} by the previous page, empty for the first
   */
  HistoryPage history(Actor actor, UUID walletId, Optional<Long> cursor, int limit);

  List<DailyStatement> statements(Actor actor, UUID walletId, LocalDate from, LocalDate to);
}
