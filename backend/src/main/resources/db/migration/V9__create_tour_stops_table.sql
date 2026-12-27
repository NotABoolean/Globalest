-- Qué es: las paradas de un tour, es decir, los lugares por los que pasa.
-- Para qué sirve: un tour puede tener hasta 20 paradas en un orden concreto. El punto que ya existía
--                 (tours.location) sigue siendo el lugar de encuentro.
CREATE TABLE tour_stops (
    id          UUID                  PRIMARY KEY,
    tour_id     UUID                  NOT NULL REFERENCES tours(id) ON DELETE CASCADE,
    position    INTEGER               NOT NULL,
    name        VARCHAR(150)          NOT NULL,
    description VARCHAR(1000),
    location    geometry(Point, 4326) NOT NULL,

    -- Estas dos reglas juntas impiden que un tour tenga más de 20 paradas:
    -- solo existen los números del 1 al 20 y ninguno se puede repetir dentro del mismo tour.
    CONSTRAINT chk_tour_stops_position CHECK (position BETWEEN 1 AND 20),
    CONSTRAINT uk_tour_stops_tour_position UNIQUE (tour_id, position)
);

-- Índices espaciales, como los de tours: "geom" para el recuadro del mapa y "geog" para el radio en metros.
CREATE INDEX idx_tour_stops_location_geom ON tour_stops USING GIST (location);
CREATE INDEX idx_tour_stops_location_geog ON tour_stops USING GIST ((location::geography));
