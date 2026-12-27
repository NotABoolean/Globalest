#!/usr/bin/env sh
set -eu

# Copia de seguridad diaria: la base de datos (PostgreSQL/PostGIS, formato -Fc) y las fotos subidas (.tar).
# Uso: BACKUP_DIR=/backups RETENTION_DAYS=14 sh scripts/backup-db.sh
# Si defines R2_REMOTE (p. ej. r2:globalest-backups), las sube con rclone.
#
# Los nombres y rutas se leen dentro de cada contenedor. Así este script no tiene que abrir .env.prod, que no
# es un archivo de shell: un paréntesis en PLACES_USER_AGENT bastaba para que la copia fallara.

ENV_FILE="${ENV_FILE:-.env.prod}"
COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.prod.yml}"
BACKUP_DIR="${BACKUP_DIR:-./backups}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"

umask 077 # las copias llevan datos personales: solo las lee quien las crea
mkdir -p "$BACKUP_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"

# save SERVICIO ARCHIVO ORDEN: guarda lo que escribe la orden dentro del contenedor. El archivo solo recibe su
# nombre definitivo si todo ha ido bien, para no confundir una copia a medias con una buena.
save() {
  out="$BACKUP_DIR/$2"
  echo "Generando $out ..."
  if ! docker compose --env-file "$ENV_FILE" -f "$COMPOSE_FILE" exec -T "$1" sh -c "$3" > "$out.part" || [ ! -s "$out.part" ]; then
    rm -f "$out.part"
    echo "Error: no se pudo generar $out." >&2
    exit 1
  fi
  mv "$out.part" "$out"

  if [ -n "${R2_REMOTE:-}" ]; then
    echo "Subiendo $out a $R2_REMOTE ..."
    rclone copy "$out" "$R2_REMOTE"
  fi
}

# Primero la base y después las fotos: así están también las fotos de todo lo que hay en la base.
save postgres "globalest-${STAMP}.dump" 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc'
save backend "globalest-fotos-${STAMP}.tar" 'cd "$MEDIA_UPLOAD_DIR" && find . -type f -print0 | tar --null -T - -cf -'

echo "Eliminando copias locales con más de $RETENTION_DAYS días..."
find "$BACKUP_DIR" -name "globalest-*" -type f -mtime "+$RETENTION_DAYS" -delete
echo "Copia completada: $BACKUP_DIR (${STAMP})"
