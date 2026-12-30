package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.application.model.DailyStatement;
import io.github.akuthan.walletledger.application.port.out.ProcessedEventRepository;
import io.github.akuthan.walletledger.application.port.out.StatementRepository;
import io.github.akuthan.walletledger.domain.model.CurrencyCode;
import io.github.akuthan.walletledger.domain.model.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Plain SQL for the read model: atomic upserts are simpler here than entity round trips. */
@Repository
class StatementJdbcAdapter implements StatementRepository, ProcessedEventRepository {

  private static final String UPSERT =
      """
      INSERT INTO daily_statement
          (wallet_id, statement_date, currency, total_in, total_out, transaction_count, updated_at)
      VALUES (?, ?, ?, ?, ?, 1, now())
      ON CONFLICT (wallet_id, statement_date) DO UPDATE SET
          total_in = daily_statement.total_in + EXCLUDED.total_in,
          total_out = daily_statement.total_out + EXCLUDED.total_out,
          transaction_count = daily_statement.transaction_count + 1,
          updated_at = now()
      """;

  private final JdbcTemplate jdbc;

  StatementJdbcAdapter(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void addInflow(UUID walletId, LocalDate date, Money amount) {
    jdbc.update(UPSERT, walletId, date, amount.currency().name(), amount.amount(), BigDecimal.ZERO);
  }

  @Override
  public void addOutflow(UUID walletId, LocalDate date, Money amount) {
    jdbc.update(UPSERT, walletId, date, amount.currency().name(), BigDecimal.ZERO, amount.amount());
  }

  @Override
  public List<DailyStatement> find(UUID walletId, LocalDate from, LocalDate to) {
    return jdbc.query(
        """
        SELECT wallet_id, statement_date, currency, total_in, total_out, transaction_count
        FROM daily_statement
        WHERE wallet_id = ? AND statement_date BETWEEN ? AND ?
        ORDER BY statement_date DESC
        """,
        (rs, rowNum) ->
            new DailyStatement(
                rs.getObject("wallet_id", UUID.class),
                rs.getObject("statement_date", LocalDate.class),
                CurrencyCode.valueOf(rs.getString("currency")),
                rs.getBigDecimal("total_in"),
                rs.getBigDecimal("total_out"),
                rs.getInt("transaction_count")),
        walletId,
        from,
        to);
  }

  @Override
  public boolean markProcessed(String consumer, UUID eventId) {
    int inserted =
        jdbc.update(
            "INSERT INTO processed_event (consumer, event_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
            consumer,
            eventId);
    return inserted == 1;
  }
}
