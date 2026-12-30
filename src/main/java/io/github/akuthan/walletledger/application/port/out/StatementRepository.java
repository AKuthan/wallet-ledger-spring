package io.github.akuthan.walletledger.application.port.out;

import io.github.akuthan.walletledger.application.model.DailyStatement;
import io.github.akuthan.walletledger.domain.model.Money;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface StatementRepository {

  void addInflow(UUID walletId, LocalDate date, Money amount);

  void addOutflow(UUID walletId, LocalDate date, Money amount);

  List<DailyStatement> find(UUID walletId, LocalDate from, LocalDate to);
}
