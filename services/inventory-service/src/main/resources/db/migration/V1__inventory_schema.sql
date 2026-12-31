-- Seats that are paid for. The primary key (show_id, seat_id) is the last line of defence:
-- even if every other check failed, Postgres refuses to store the same seat twice for a show.
CREATE TABLE booked_seat (
    show_id    BIGINT      NOT NULL,
    seat_id    BIGINT      NOT NULL,
    booking_id UUID        NOT NULL,
    booked_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (show_id, seat_id)
);
CREATE INDEX idx_booked_seat_booking ON booked_seat (booking_id);
