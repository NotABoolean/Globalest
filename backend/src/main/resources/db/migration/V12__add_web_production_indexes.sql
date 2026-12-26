-- Índices orientados a producción web para ordenación del mapa y conteo rápido de plazas confirmadas.
CREATE INDEX IF NOT EXISTS idx_tours_promoted_created
    ON tours (promoted DESC, created_at DESC, id DESC);

CREATE INDEX IF NOT EXISTS idx_bookings_occurrence_confirmed_seats
    ON bookings (occurrence_id) INCLUDE (seats)
    WHERE status = 'CONFIRMED';

CREATE INDEX IF NOT EXISTS idx_bookings_tour_confirmed_seats
    ON bookings (tour_id, occurrence_id) INCLUDE (seats)
    WHERE status = 'CONFIRMED';
