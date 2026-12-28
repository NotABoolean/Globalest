-- Qué hace: guarda cuándo y por qué se canceló cada reserva y cada salida.
-- Para qué sirve: el viajero puede saber qué pasó, y queda escrito qué causa mayor alegó el autor. Lo cancelado
-- antes de esta versión se queda sin motivo: no se sabe y no se inventa.
ALTER TABLE bookings
    ADD COLUMN cancelled_at    TIMESTAMPTZ,
    ADD COLUMN cancel_reason   VARCHAR(32),
    ADD COLUMN cancel_category VARCHAR(16);

-- cancel_note es interna: puede contener datos de salud y no se enseña a nadie.
ALTER TABLE tour_occurrences
    ADD COLUMN cancelled_at    TIMESTAMPTZ,
    ADD COLUMN cancel_reason   VARCHAR(32),
    ADD COLUMN cancel_category VARCHAR(16),
    ADD COLUMN cancel_note     VARCHAR(500);

-- Una salida cancelada no impide crear otra el mismo día a la misma hora.
DROP INDEX uk_tour_occurrences_tour_date_start;
CREATE UNIQUE INDEX uk_tour_occurrences_tour_date_start
    ON tour_occurrences (tour_id, occurrence_date, start_time) WHERE cancelled_at IS NULL;
