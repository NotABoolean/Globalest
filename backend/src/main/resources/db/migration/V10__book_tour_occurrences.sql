-- Qué hace: cada reserva pasa a ser de una salida concreta (tour_occurrences) y no del tour en general.
-- Para qué sirve: las plazas se cuentan por salida. Antes se contaban por tour y no se liberaban nunca.

-- La zona horaria dice de qué lugar son las horas de la salida. Se rellena en V11, porque hay que
-- calcularla a partir de las coordenadas y eso no se puede hacer con SQL.
ALTER TABLE tour_occurrences ADD COLUMN time_zone VARCHAR(64);

-- Las reservas anteriores no tienen fecha: se cancelan.
UPDATE bookings
SET status = 'CANCELLED', updated_at = NOW(), version = version + 1
WHERE status = 'CONFIRMED';

ALTER TABLE bookings ADD COLUMN occurrence_id UUID;

-- La pareja (salida, tour) tiene que existir: impide guardar una salida de otro tour.
ALTER TABLE tour_occurrences ADD CONSTRAINT uk_tour_occurrences_id_tour UNIQUE (id, tour_id);
ALTER TABLE bookings ADD CONSTRAINT fk_bookings_occurrence
    FOREIGN KEY (occurrence_id, tour_id) REFERENCES tour_occurrences (id, tour_id);

-- Solo las reservas antiguas, ya canceladas, pueden quedarse sin salida.
ALTER TABLE bookings ADD CONSTRAINT chk_bookings_confirmed_has_occurrence
    CHECK (status = 'CANCELLED' OR occurrence_id IS NOT NULL);

CREATE INDEX idx_bookings_occurrence_status ON bookings (occurrence_id, status);
