package io.github.akuthan.walletledger.adapters.persistence;

import io.github.akuthan.walletledger.application.model.BalanceMismatch;
import io.github.akuthan.walletledger.application.port.out.ReconciliationQueries;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ReconciliationJdbcAdapter implements ReconciliationQueries {

  private final JdbcTemplate jdbc;

  ReconciliationJdbcAdapter(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<UUID> findUnbalancedTransactionIds() {
    return jdbc.query(
        """
        SELECT transaction_id
        FROM ledger_entry
        GROUP BY transaction_id
        HAVING SUM(CASE WHEN direction = 'DEBIT' THEN amount ELSE -amount END) <> 0
        """,
        (rs, rowNum) -> rs.getObject("transaction_id", UUID.class));
  }

  @Override
  public List<BalanceMismatch> findBalanceMismatches() {
    // Wallet accounts are liabilities: credits increase the balance, debits decrease it.
    return jdbc.query(
        """
        SELECT w.id, w.balance AS stored_balance,
               COALESCE(SUM(CASE WHEN e.direction = 'CREDIT' THEN e.amount ELSE -e.amount END), 0)
                   AS ledger_balance
        FROM wallet w
        LEFT JOIN ledger_entry e ON e.account_id = w.ledger_account_id
        GROUP BY w.id, w.balance
        HAVING w.balance <>
               COALESCE(SUM(CASE WHEN e.direction = 'CREDIT' THEN e.amount ELSE -e.amount END), 0)
        """,
        (rs, rowNum) ->
            new BalanceMismatch(
                rs.getObject("id", UUID.class),
                rs.getBigDecimal("stored_balance"),
                rs.getBigDecimal("ledger_balance")));
  }
}
