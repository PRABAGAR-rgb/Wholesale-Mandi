# Database Backup, Restoration & Disaster Recovery Guide

## 1. Automated & Manual Backups
- **Windows:** `scripts/backup-database.ps1`, `scripts/verify-backup.ps1`, `scripts/restore-database.ps1`
- **Linux VPS:** `scripts/backup-database.sh`, `scripts/verify-backup.sh`, `scripts/restore-database.sh`
- Uses temporary MySQL `--defaults-extra-file` options files so passwords never appear in shell history or process arguments, runs `mysqldump --single-transaction --routines --triggers`, generates SHA-256 checksums + JSON metadata, and enforces configurable retention (`30` days default).

## 2. Verification & Isolated Restore Rule
- Always run `verify-backup.ps1` / `verify-backup.sh` (validates file size, SHA-256 hash, and SQL `Dump completed` marker).
- **Isolated Testing:** `restore-database.ps1` targets `freshbulk_restore_verify` by default and explicitly refuses to overwrite live `freshbulk_db` without `-ConfirmOverwrite`.

## 3. Disaster Recovery Targets & Runbook
- **Proposed Targets (Advisory):** RPO = `24 hours` (daily automated backups), RTO = `4 hours`.
- **Deployment Rollback (`scripts/rollback.sh`):** Rolls back `backend`/`frontend` Docker images cleanly while preserving `freshbulk_mysql_data`. Never blindly restore stale backups over live order/payment data without DBA review.
