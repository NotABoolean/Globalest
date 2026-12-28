-- Qué hace: un tour no puede tener dos salidas el mismo día a la misma hora.
-- Para qué sirve: un doble clic creaba la misma salida dos veces y las reservas se repartían entre las dos.

-- Si ya hay repetidas, se unen en la más antigua. El id es un UUID v7, así que el menor es el primero que se creó.
CREATE TEMP TABLE repeated_occurrences ON COMMIT DROP AS
SELECT id, kept_id
FROM (
    SELECT id, first_value(id) OVER (PARTITION BY tour_id, occurrence_date, start_time ORDER BY id) AS kept_id
    FROM tour_occurrences
) o
WHERE id <> kept_id;

UPDATE bookings b
SET occurrence_id = r.kept_id
FROM repeated_occurrences r
WHERE b.occurrence_id = r.id;

DELETE FROM tour_occurrences o
USING repeated_occurrences r
WHERE o.id = r.id;

-- Al juntar las reservas pueden no caber. La salida crece lo justo para no dejar a nadie fuera.
UPDATE tour_occurrences o
SET capacity = booked.seats
FROM (
    SELECT occurrence_id, SUM(seats) AS seats
    FROM bookings
    WHERE status = 'CONFIRMED' AND occurrence_id IN (SELECT kept_id FROM repeated_occurrences)
    GROUP BY occurrence_id
) booked
WHERE o.id = booked.occurrence_id AND booked.seats > o.capacity;

-- Sustituye al índice normal de V5, que tenía estas mismas columnas.
CREATE UNIQUE INDEX uk_tour_occurrences_tour_date_start ON tour_occurrences (tour_id, occurrence_date, start_time);
DROP INDEX idx_tour_occurrences_tour_date;
