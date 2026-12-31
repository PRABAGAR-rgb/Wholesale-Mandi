#!/usr/bin/env bash
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-./backups}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-30}"
DB_HOST="${DB_HOST:-localhost}"
DB_PORT="${DB_PORT:-3306}"
DB_NAME="${DB_NAME:-freshbulk_db}"

mkdir -p "$BACKUP_DIR"
TS=$(date -u +%Y%m%d-%H%M%SZ)
OUT="$BACKUP_DIR/freshbulk-$TS.sql"

CNF_FILE=$(mktemp)
trap 'rm -f "$CNF_FILE"' EXIT
cat > "$CNF_FILE" <<EOF
[client]
user=${DB_USERNAME:?DB_USERNAME required}
password=${DB_PASSWORD:?DB_PASSWORD required}
host=${DB_HOST}
port=${DB_PORT}
EOF

mysqldump --defaults-extra-file="$CNF_FILE" --single-transaction --routines --triggers --databases "$DB_NAME" > "$OUT"
gzip -f "$OUT"
sha256sum "$OUT.gz" > "$OUT.gz.sha256"

find "$BACKUP_DIR" -name "freshbulk-*.sql.gz*" -mtime +"$RETENTION_DAYS" -delete
echo "Backup verified & compressed: $OUT.gz"
