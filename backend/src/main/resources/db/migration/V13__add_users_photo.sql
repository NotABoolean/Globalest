-- Foto de perfil: solo el nombre del archivo. Vacío significa que se enseña la inicial del nombre.
ALTER TABLE users ADD COLUMN photo VARCHAR(64);
