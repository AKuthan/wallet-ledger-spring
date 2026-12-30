-- Transactional outbox: events are inserted in the same transaction as the
-- business change and published to Kafka by the relay.
CREATE TABLE outbox_event (
    id             UUID         PRIMARY KEY,
    aggregate_type VARCHAR(50)  NOT NULL,
    aggregate_id   UUID         NOT NULL,
    event_type     VARCHAR(100) NOT NULL,
    payload        JSONB        NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL,
    published_at   TIMESTAMPTZ
);

-- The relay only ever scans unpublished rows, oldest first.
CREATE INDEX ix_outbox_event_unpublished ON outbox_event (created_at) WHERE published_at IS NULL;

-- Consumer-side deduplication (Kafka delivery is at-least-once).
CREATE TABLE processed_event (
    consumer     VARCHAR(100) NOT NULL,
    event_id     UUID         NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (consumer, event_id)
);

-- Read model built from Kafka events: one row per wallet per UTC day.
CREATE TABLE daily_statement (
    wallet_id         UUID           NOT NULL,
    statement_date    DATE           NOT NULL,
    currency          VARCHAR(3)     NOT NULL,
    total_in          NUMERIC(19, 2) NOT NULL DEFAULT 0,
    total_out         NUMERIC(19, 2) NOT NULL DEFAULT 0,
    transaction_count INTEGER        NOT NULL DEFAULT 0,
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT now(),
    PRIMARY KEY (wallet_id, statement_date)
);
