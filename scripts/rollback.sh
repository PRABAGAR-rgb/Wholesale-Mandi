#!/usr/bin/env bash
set -euo pipefail
PREV_TAG="${1:?Usage: rollback.sh <previous-image-tag>}"
echo "Rolling back FreshBulk containers cleanly to tag: $PREV_TAG (preserving database volumes; no automatic destructive restore)"
export FRESHBULK_IMAGE_TAG="$PREV_TAG"
docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d --no-deps backend frontend
curl -fsS http://localhost/api/v1/health | grep -q '"status":"UP"'
echo "Rollback completed cleanly."
