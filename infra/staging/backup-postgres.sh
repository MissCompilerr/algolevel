#!/usr/bin/env bash
set -euo pipefail

# Daily PostgreSQL backup script for AlgoLevel staging.
# Cron example (02:30 UTC daily):
#   30 2 * * * /opt/algolevel/infra/staging/backup-postgres.sh >> /var/log/algolevel-backup.log 2>&1

BACKUP_DIR="${BACKUP_DIR:-/opt/algolevel/backups}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
CONTAINER_NAME="${POSTGRES_CONTAINER:-algolevel-postgres}"
DB_NAME="${DB_NAME:-algolevel_staging}"
DB_USER="${DB_USER:-algolevel}"

mkdir -p "$BACKUP_DIR"
TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"
OUT_FILE="${BACKUP_DIR}/${DB_NAME}_${TIMESTAMP}.dump"

echo "[$(date -u +%FT%TZ)] Starting backup to ${OUT_FILE}"
docker exec "$CONTAINER_NAME" pg_dump -U "$DB_USER" -d "$DB_NAME" -Fc > "$OUT_FILE"
gzip -f "$OUT_FILE"

find "$BACKUP_DIR" -name "${DB_NAME}_*.dump.gz" -type f -mtime "+${RETENTION_DAYS}" -delete
echo "[$(date -u +%FT%TZ)] Backup complete: ${OUT_FILE}.gz"

# Restore example:
#   gunzip -c /opt/algolevel/backups/algolevel_staging_YYYYMMDDTHHMMSSZ.dump.gz \
#     | docker exec -i algolevel-postgres pg_restore -U algolevel -d algolevel_staging --clean --if-exists
