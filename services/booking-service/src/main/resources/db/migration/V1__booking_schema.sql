CREATE TABLE booking (
    id            UUID PRIMARY KEY,
    user_id       VARCHAR(100)  NOT NULL,           -- Keycloak subject (sub)
    user_email    VARCHAR(200),
    user_name     VARCHAR(200),
    show_id       BIGINT        NOT NULL,
    show_title    VARCHAR(200)  NOT NULL,           -- copied from catalog so history survives catalog changes
    venue_name    VARCHAR(150)  NOT NULL,
    screen_name   VARCHAR(50)   NOT NULL,
    starts_at     TIMESTAMPTZ   NOT NULL,
    status        VARCHAR(20)   NOT NULL,           -- PENDING_PAYMENT | CONFIRMED | CANCELLED | EXPIRED | FAILED
    refund_status VARCHAR(20)   NOT NULL,           -- NONE | REQUESTED | REFUNDED
    total         NUMERIC(10,2) NOT NULL,
    payment_id    UUID,
    ticket_code   VARCHAR(100),
    expires_at    TIMESTAMPTZ   NOT NULL,           -- end of the payment window
    created_at    TIMESTAMPTZ   NOT NULL,
    updated_at    TIMESTAMPTZ   NOT NULL,
    version       BIGINT        NOT NULL DEFAULT 0  -- optimistic locking: expiry job vs payment event
);
CREATE INDEX idx_booking_user ON booking (user_id, created_at DESC);
CREATE INDEX idx_booking_pending_expiry ON booking (expires_at) WHERE status = 'PENDING_PAYMENT';

CREATE TABLE booking_seat (
    booking_id  UUID          NOT NULL REFERENCES booking (id) ON DELETE CASCADE,
    seat_id     BIGINT        NOT NULL,
    seat_label  VARCHAR(10)   NOT NULL,
    category    VARCHAR(20)   NOT NULL,
    price       NUMERIC(10,2) NOT NULL,
    PRIMARY KEY (booking_id, seat_id)
);

-- Transactional outbox + idempotent consumer tables (used by common-messaging)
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
