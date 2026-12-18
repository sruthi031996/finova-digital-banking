#!/usr/bin/env bash
set -eu
for i in $(seq 1 120); do
  if curl -fsS http://localhost:8080/actuator/health >/dev/null && curl -fsS http://localhost:5173/ >/dev/null; then exit 0; fi
  sleep 3
done
docker compose -f docker-compose.yml -f docker-compose.deploy.yml logs --tail=100 backend
exit 1
