-- Cuándo eliminó su autor el tour; vacío mientras está publicado. La fila no se borra porque las reservas
-- apuntan a ella: quien ya hizo el tour, o lo tenía reservado, tiene que poder ver qué era.
ALTER TABLE tours ADD COLUMN deleted_at TIMESTAMPTZ;
