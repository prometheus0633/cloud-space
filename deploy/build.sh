#!/bin/bash
# Tests the app and builds target/cloud-space-*.jar. Needs only Docker, not Java or Maven.
set -euo pipefail

cd "$(dirname "$0")/.."

socket=${DOCKER_HOST:-unix:///var/run/docker.sock}
socket=${socket#unix://}

# The container's root user is you in rootless Docker, and the real root otherwise.
owner=$(id -u):$(id -g)
if docker info --format '{{.SecurityOptions}}' | grep -q rootless; then
    owner=0:0
fi

# The tests start their own PostgreSQL container, so they need the Docker socket.
docker run --rm --network host \
    -v "$PWD:/app" -w /app \
    -v cloud-space-maven:/root/.m2 \
    -v "$socket:/var/run/docker.sock" \
    -e TESTCONTAINERS_HOST_OVERRIDE=localhost \
    -e TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE="$socket" \
    maven:3.9-eclipse-temurin-21 \
    bash -c "mvn -B -ntp clean package; result=\$?; chown -R $owner target; exit \$result"
