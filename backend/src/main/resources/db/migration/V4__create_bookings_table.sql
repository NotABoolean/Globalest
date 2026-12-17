CREATE TABLE bookings (
    id              UUID           PRIMARY KEY,
    version         BIGINT         NOT NULL DEFAULT 0,
    tour_id         UUID           NOT NULL REFERENCES tours(id),
    user_id         UUID           NOT NULL REFERENCES users(id),
    seats           INTEGER        NOT NULL,
    total_price     NUMERIC(12, 2) NOT NULL,
    status          VARCHAR(32)    NOT NULL,
    idempotency_key VARCHAR(128),
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_bookings_seats_positive       CHECK (seats > 0),
    CONSTRAINT chk_bookings_total_non_negative   CHECK (total_price >= 0)
);

CREATE INDEX idx_bookings_user_created ON bookings(user_id, created_at DESC);
CREATE INDEX idx_bookings_tour_status  ON bookings(tour_id, status);
CREATE UNIQUE INDEX uk_bookings_user_idempotency
    ON bookings(user_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
