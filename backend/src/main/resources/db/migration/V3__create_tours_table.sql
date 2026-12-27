CREATE TABLE tours (
    id               UUID                   PRIMARY KEY,
    version          BIGINT                 NOT NULL DEFAULT 0,
    author_id        UUID                   NOT NULL REFERENCES users(id),
    author_role      VARCHAR(32)            NOT NULL,
    name             VARCHAR(150)           NOT NULL,
    description      VARCHAR(2000)          NOT NULL,
    price            NUMERIC(12, 2)         NOT NULL,
    duration_seconds BIGINT                 NOT NULL,
    location         geometry(Point, 4326)  NOT NULL,
    capacity         INTEGER                NOT NULL,
    promoted         BOOLEAN                NOT NULL DEFAULT FALSE,
    created_at       TIMESTAMPTZ            NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ            NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_tours_price_non_negative CHECK (price >= 0),
    CONSTRAINT chk_tours_duration_positive  CHECK (duration_seconds > 0),
    CONSTRAINT chk_tours_capacity_positive  CHECK (capacity > 0),
    CONSTRAINT chk_tours_promoted_company   CHECK (NOT promoted OR author_role = 'COMPANY')
);

CREATE INDEX idx_tours_author_id     ON tours(author_id);
CREATE INDEX idx_tours_location_geom ON tours USING GIST (location);
CREATE INDEX idx_tours_location_geog ON tours USING GIST ((location::geography));
