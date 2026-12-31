#!/usr/bin/env bash
set -euo pipefail
COMPOSE_FILES="${COMPOSE_FILES:--f docker-compose.yml -f docker-compose.prod.yml}"
echo "Building and validating services..."
docker compose $COMPOSE_FILES config --quiet
docker compose $COMPOSE_FILES build
docker compose $COMPOSE_FILES up -d
sleep 10
curl -fsS http://localhost/api/v1/health | grep -q '"status":"UP"'
echo "Deployment verified healthy!"
