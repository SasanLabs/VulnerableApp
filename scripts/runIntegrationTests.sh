#!/bin/bash
# Builds this app, starts it behind VulnerableApp-facade and runs the integration tests.
set -euo pipefail

cd "$(dirname "$0")/.."

# A separate project name keeps the containers and volumes of a normal run untouched.
compose() {
    docker compose -p vulnerableapp-integration \
        -f docker-compose.without_llm.yml -f docker-compose.integration.yml "$@"
}

cleanup() {
    status=$?
    if [ "$status" -ne 0 ]; then
        compose logs --no-color --tail 200 || true
    fi
    # Report a failed cleanup, but do not hide the exit code of failed tests.
    if ! compose down -v --remove-orphans && [ "$status" -eq 0 ]; then
        status=1
    fi
    exit "$status"
}

./gradlew jibDockerBuild
trap cleanup EXIT
# The other apps come from Docker Hub. Get their latest images, not an old local copy.
compose pull VulnerableApp-facade VulnerableApp-jsp VulnerableApp-php
compose up -d
./gradlew integrationTest
