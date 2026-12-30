package io.github.akuthan.walletledger.domain.model;

/**
 * Side of a ledger entry. Wallet accounts are liabilities of the platform, so a CREDIT increases a
 * wallet's balance and a DEBIT decreases it.
 */
public enum EntryDirection {
  DEBIT,
  CREDIT;

  public EntryDirection opposite() {
    return this == DEBIT ? CREDIT : DEBIT;
  }
}
