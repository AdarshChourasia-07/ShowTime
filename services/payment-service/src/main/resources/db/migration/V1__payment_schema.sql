CREATE TABLE payment (
    id             UUID PRIMARY KEY,
    booking_id     UUID          NOT NULL UNIQUE,   -- idempotency: one payment per booking, even if create is retried
    user_id        VARCHAR(100)  NOT NULL,
    amount         NUMERIC(10,2) NOT NULL CHECK (amount >= 0),
    status         VARCHAR(20)   NOT NULL,          -- PENDING | SUCCEEDED | FAILED | CANCELLED | REFUNDED
    provider       VARCHAR(20)   NOT NULL,          -- MOCKPAY (swap for RAZORPAY/STRIPE later)
    provider_ref   VARCHAR(100),
    failure_reason VARCHAR(300),
    expires_at     TIMESTAMPTZ   NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL,
    updated_at     TIMESTAMPTZ   NOT NULL,
    version        BIGINT        NOT NULL DEFAULT 0
);
CREATE INDEX idx_payment_user ON payment (user_id);

CREATE TABLE outbox (
    id           UUID PRIMARY KEY,
    topic        VARCHAR(100) NOT NULL,
    message_key  VARCHAR(100) NOT NULL,
    event_type   VARCHAR(100) NOT NULL,
    payload      TEXT         NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    published_at TIMESTAMPTZ
);
CREATE INDEX idx_outbox_unpublished ON outbox (created_at) WHERE published_at IS NULL;

CREATE TABLE processed_event (
    event_id     UUID         NOT NULL,
    consumer     VARCHAR(100) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (event_id, consumer)
);
