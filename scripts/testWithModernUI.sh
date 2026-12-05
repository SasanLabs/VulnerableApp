#!/bin/bash
set -e

if ! docker compose version >/dev/null 2>&1; then
    echo 'Docker Compose is required. Install the Docker Compose plugin and verify with "docker compose version".' >&2
    exit 1
fi

echo "Building local VulnerableApp image..."
./gradlew jibDockerBuild

echo "Starting VulnerableApp with Modern UI (Facade)..."
docker compose -f docker/compose/docker-compose.local.yml up
