CREATE TABLE categories (
    id   UUID        PRIMARY KEY,
    slug VARCHAR(60) NOT NULL UNIQUE,
    name VARCHAR(60) NOT NULL
);

CREATE TABLE tour_categories (
    tour_id     UUID NOT NULL REFERENCES tours(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    PRIMARY KEY (tour_id, category_id)
);
CREATE INDEX idx_tour_categories_category_id ON tour_categories(category_id);

CREATE TABLE tour_images (
    id       UUID         PRIMARY KEY,
    tour_id  UUID         NOT NULL REFERENCES tours(id) ON DELETE CASCADE,
    url      VARCHAR(500) NOT NULL,
    position INTEGER      NOT NULL DEFAULT 0
);
CREATE INDEX idx_tour_images_tour_id ON tour_images(tour_id, position);

CREATE TABLE tour_occurrences (
    id              UUID    PRIMARY KEY,
    tour_id         UUID    NOT NULL REFERENCES tours(id) ON DELETE CASCADE,
    occurrence_date DATE    NOT NULL,
    start_time      TIME    NOT NULL,
    end_time        TIME    NOT NULL,
    capacity        INTEGER NOT NULL,

    CONSTRAINT chk_occurrences_capacity_positive CHECK (capacity > 0),
    CONSTRAINT chk_occurrences_time_range        CHECK (end_time > start_time)
);
CREATE INDEX idx_tour_occurrences_tour_date ON tour_occurrences(tour_id, occurrence_date, start_time);

CREATE TABLE reviews (
    id         UUID          PRIMARY KEY,
    tour_id    UUID          NOT NULL REFERENCES tours(id) ON DELETE CASCADE,
    user_id    UUID          NOT NULL REFERENCES users(id),
    rating     INTEGER       NOT NULL,
    comment    VARCHAR(1000),
    created_at TIMESTAMPTZ   NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_reviews_rating_range CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT uk_reviews_tour_user     UNIQUE (tour_id, user_id)
);
CREATE INDEX idx_reviews_tour_created ON reviews(tour_id, created_at DESC);
CREATE INDEX idx_reviews_user_id      ON reviews(user_id);
