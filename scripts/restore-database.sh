#!/usr/bin/env bash
set -euo pipefail
BACKUP_FILE="${1:?Usage: restore-database.sh <backup.sql.gz> [target_db]}"
TARGET_DB="${2:-freshbulk_restore_verify}"

if [ "$TARGET_DB" = "freshbulk_db" ] && [ "${CONFIRM_OVERWRITE:-}" != "YES" ]; then
  echo "Refusing to overwrite live freshbulk_db without CONFIRM_OVERWRITE=YES"
  exit 1
fi

./scripts/verify-backup.sh "$BACKUP_FILE"
CNF_FILE=$(mktemp)
trap 'rm -f "$CNF_FILE"' EXIT
cat > "$CNF_FILE" <<EOF
[client]
user=${DB_USERNAME:?DB_USERNAME required}
password=${DB_PASSWORD:?DB_PASSWORD required}
host=${DB_HOST:-localhost}
port=${DB_PORT:-3306}
EOF

mysql --defaults-extra-file="$CNF_FILE" -e "CREATE DATABASE IF NOT EXISTS \`$TARGET_DB\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
gunzip -c "$BACKUP_FILE" | sed "s/USE \`freshbulk_db\`/USE \`$TARGET_DB\`/g" | mysql --defaults-extra-file="$CNF_FILE" "$TARGET_DB"
echo "Restored cleanly into: $TARGET_DB"
