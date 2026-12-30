-- Core schema: customers, wallets, the double-entry ledger and money movements.

CREATE TABLE customer (
    id         UUID         PRIMARY KEY,
    full_name  VARCHAR(200) NOT NULL,
    email      VARCHAR(320) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_customer_email UNIQUE (email)
);

CREATE TABLE ledger_account (
    id         UUID        PRIMARY KEY,
    type       VARCHAR(20) NOT NULL,
    currency   VARCHAR(3)  NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_ledger_account_type CHECK (type IN ('WALLET', 'SETTLEMENT')),
    CONSTRAINT ck_ledger_account_currency CHECK (currency IN ('TRY', 'EUR', 'USD'))
);

-- Exactly one settlement account per currency. It represents money outside the
-- platform (the counterparty of top-ups and withdrawals) and may go negative.
CREATE UNIQUE INDEX uq_ledger_account_settlement
    ON ledger_account (currency) WHERE type = 'SETTLEMENT';

INSERT INTO ledger_account (id, type, currency, created_at) VALUES
    ('00000000-0000-0000-0000-000000000001', 'SETTLEMENT', 'TRY', now()),
    ('00000000-0000-0000-0000-000000000002', 'SETTLEMENT', 'EUR', now()),
    ('00000000-0000-0000-0000-000000000003', 'SETTLEMENT', 'USD', now());

CREATE TABLE wallet (
    id                UUID           PRIMARY KEY,
    customer_id       UUID           NOT NULL REFERENCES customer (id),
    currency          VARCHAR(3)     NOT NULL,
    ledger_account_id UUID           NOT NULL REFERENCES ledger_account (id),
    -- Cached projection of the ledger; the reconciliation job verifies it.
    balance           NUMERIC(19, 2) NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uq_wallet_customer_currency UNIQUE (customer_id, currency),
    CONSTRAINT uq_wallet_ledger_account UNIQUE (ledger_account_id),
    CONSTRAINT ck_wallet_currency CHECK (currency IN ('TRY', 'EUR', 'USD')),
    CONSTRAINT ck_wallet_balance_non_negative CHECK (balance >= 0)
);

CREATE TABLE ledger_transaction (
    id           UUID        PRIMARY KEY,
    type         VARCHAR(20) NOT NULL,
    reference_id UUID        NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_ledger_transaction_type
        CHECK (type IN ('TOP_UP', 'WITHDRAWAL', 'TRANSFER', 'REVERSAL'))
);

CREATE INDEX ix_ledger_transaction_reference ON ledger_transaction (reference_id, type);

CREATE TABLE ledger_entry (
    seq            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entry_id       UUID           NOT NULL,
    transaction_id UUID           NOT NULL REFERENCES ledger_transaction (id),
    account_id     UUID           NOT NULL REFERENCES ledger_account (id),
    direction      VARCHAR(6)     NOT NULL,
    amount         NUMERIC(19, 2) NOT NULL,
    currency       VARCHAR(3)     NOT NULL,
    created_at     TIMESTAMPTZ    NOT NULL,
    CONSTRAINT uq_ledger_entry_entry_id UNIQUE (entry_id),
    CONSTRAINT ck_ledger_entry_direction CHECK (direction IN ('DEBIT', 'CREDIT')),
    CONSTRAINT ck_ledger_entry_amount_positive CHECK (amount > 0),
    CONSTRAINT ck_ledger_entry_currency CHECK (currency IN ('TRY', 'EUR', 'USD'))
);

-- Transaction history is read per account, newest first, with a seq cursor.
CREATE INDEX ix_ledger_entry_account_seq ON ledger_entry (account_id, seq DESC);
CREATE INDEX ix_ledger_entry_transaction ON ledger_entry (transaction_id);

CREATE TABLE transfer (
    id                    UUID           PRIMARY KEY,
    initiator_customer_id UUID           NOT NULL REFERENCES customer (id),
    source_wallet_id      UUID           NOT NULL REFERENCES wallet (id),
    target_wallet_id      UUID           NOT NULL REFERENCES wallet (id),
    amount                NUMERIC(19, 2) NOT NULL,
    currency              VARCHAR(3)     NOT NULL,
    status                VARCHAR(20)    NOT NULL,
    failure_reason        VARCHAR(40),
    idempotency_key       VARCHAR(100)   NOT NULL,
    created_at            TIMESTAMPTZ    NOT NULL,
    completed_at          TIMESTAMPTZ,
    reversed_at           TIMESTAMPTZ,
    CONSTRAINT uq_transfer_idempotency UNIQUE (initiator_customer_id, idempotency_key),
    CONSTRAINT ck_transfer_amount_positive CHECK (amount > 0),
    CONSTRAINT ck_transfer_distinct_wallets CHECK (source_wallet_id <> target_wallet_id),
    CONSTRAINT ck_transfer_status
        CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED', 'REVERSED')),
    CONSTRAINT ck_transfer_failure_reason
        CHECK ((status = 'FAILED') = (failure_reason IS NOT NULL))
);

-- Supports the daily limit lookups (completed transfers per customer since midnight).
CREATE INDEX ix_transfer_daily_limits ON transfer (initiator_customer_id, status, created_at);
CREATE INDEX ix_transfer_source_wallet ON transfer (source_wallet_id);
CREATE INDEX ix_transfer_target_wallet ON transfer (target_wallet_id);

CREATE TABLE top_up (
    id         UUID           PRIMARY KEY,
    wallet_id  UUID           NOT NULL REFERENCES wallet (id),
    amount     NUMERIC(19, 2) NOT NULL,
    currency   VARCHAR(3)     NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_top_up_amount_positive CHECK (amount > 0)
);

CREATE INDEX ix_top_up_wallet ON top_up (wallet_id);

CREATE TABLE withdrawal (
    id         UUID           PRIMARY KEY,
    wallet_id  UUID           NOT NULL REFERENCES wallet (id),
    amount     NUMERIC(19, 2) NOT NULL,
    currency   VARCHAR(3)     NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_withdrawal_amount_positive CHECK (amount > 0)
);

CREATE INDEX ix_withdrawal_wallet ON withdrawal (wallet_id);
