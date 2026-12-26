#!/usr/bin/env sh
set -eu

# Copia de seguridad diaria de PostgreSQL/PostGIS en formato custom (-Fc).
# Uso: BACKUP_DIR=/backups RETENTION_DAYS=14 sh scripts/backup-db.sh
# Si defines R2_REMOTE (p. ej. r2:globalest-backups), la sube con rclone.

ENV_FILE="${ENV_FILE:-.env.prod}"
COMPOSE_FILE="${COMPOSE_FILE:-docker-compose.prod.yml}"
BACKUP_DIR="${BACKUP_DIR:-./backups}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"

if [ -f "$ENV_FILE" ]; then
  set -a
  # shellcheck disable=SC1090
  . "$ENV_FILE"
  set +a
fi

mkdir -p "$BACKUP_DIR"
STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT="$BACKUP_DIR/globalest-${STAMP}.dump"

echo "Generando backup en $OUT ..."
docker compose --env-file "$ENV_FILE" -f "$COMPOSE_FILE" exec -T postgres \
  pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc > "$OUT"

if [ ! -s "$OUT" ]; then
  echo "Error: el archivo de backup está vacío." >&2
  rm -f "$OUT"
  exit 1
fi

if [ -n "${R2_REMOTE:-}" ] && command -v rclone >/dev/null 2>&1; then
  echo "Subiendo backup a $R2_REMOTE ..."
  rclone copy "$OUT" "$R2_REMOTE"
fi

echo "Eliminando backups locales con más de $RETENTION_DAYS días..."
find "$BACKUP_DIR" -name "globalest-*.dump" -type f -mtime "+$RETENTION_DAYS" -delete
echo "Backup completado: $OUT"
