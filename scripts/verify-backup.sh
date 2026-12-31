#!/usr/bin/env bash
set -euo pipefail
BACKUP_FILE="${1:?Usage: verify-backup.sh <backup.sql.gz>}"
test -s "$BACKUP_FILE"
if [ -f "$BACKUP_FILE.sha256" ]; then
  sha256sum -c "$BACKUP_FILE.sha256"
fi
gzip -t "$BACKUP_FILE"
echo "Backup integrity verified cleanly: $BACKUP_FILE"
