#!/bin/bash
set -e

if docker compose version >/dev/null 2>&1; then
    compose=(docker compose)
elif docker-compose version >/dev/null 2>&1; then
    compose=(docker-compose)
else
    echo "Docker Compose is required. Install docker compose or docker-compose." >&2
    exit 1
fi

echo "Building local VulnerableApp image..."
./gradlew jibDockerBuild

echo "Starting VulnerableApp with Modern UI (Facade)..."
"${compose[@]}" -f docker-compose.local.yml up
