-- Qué hace: permite borrar de verdad la fila de un usuario.
-- Para qué sirve: al eliminar una cuenta no quedan ni el nombre, ni el correo, ni la contraseña.

-- Sus reservas se borran con él.
ALTER TABLE bookings DROP CONSTRAINT bookings_user_id_fkey;
ALTER TABLE bookings ADD CONSTRAINT bookings_user_id_fkey
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

-- Sus reseñas se quedan, sin autor: la nota media de los tours no cambia.
ALTER TABLE reviews ALTER COLUMN user_id DROP NOT NULL;
ALTER TABLE reviews DROP CONSTRAINT reviews_user_id_fkey;
ALTER TABLE reviews ADD CONSTRAINT reviews_user_id_fkey
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL;

-- Sus tours con reservas de otras personas se quedan ocultos y sin autor: el viajero aún ve qué reservó.
ALTER TABLE tours ALTER COLUMN author_id DROP NOT NULL;
ALTER TABLE tours DROP CONSTRAINT tours_author_id_fkey;
ALTER TABLE tours ADD CONSTRAINT tours_author_id_fkey
    FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE SET NULL;

-- Un tour publicado siempre tiene autor. Si algo intentara borrar al autor sin retirar antes sus tours,
-- PostgreSQL lo rechaza.
ALTER TABLE tours ADD CONSTRAINT chk_tours_published_has_author
    CHECK (author_id IS NOT NULL OR deleted_at IS NOT NULL);
