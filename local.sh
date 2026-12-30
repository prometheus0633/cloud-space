#!/bin/bash
# Runs Cloud Space on this computer. Needs only Docker.
#   ./local.sh         start it, building it first if the code changed
#   ./local.sh stop    stop it, keeping the data
#   ./local.sh logs    show what the app is doing
set -euo pipefail
cd "$(dirname "$0")"

case ${1:-start} in
stop) exec docker compose down ;;
logs) exec docker compose logs --follow app ;;
start) ;;
*) echo "Usage: ./local.sh [start|stop|logs]"; exit 1 ;;
esac

# First run: choose where the data goes and create a database password. Git ignores .env.
if [[ ! -f .env ]]; then
    (umask 077; cat > .env <<ENV
CLOUD_DATA=${CLOUD_DATA:-$HOME/goinfre/cloudsp}
DB_PASSWORD=$(od -An -N24 -tx1 /dev/urandom | tr -d ' \n')
DEFAULT_QUOTA=500MB
ENV
    )
fi

jar=target/cloud-space-0.1.0-SNAPSHOT.jar
if [[ ! -f $jar || -n $(find src pom.xml -newer "$jar" -print -quit) ]]; then
    echo "Testing and building the app"
    deploy/build.sh
fi

data=${CLOUD_DATA:-$(sed -n 's/^CLOUD_DATA=//p' .env)}
mkdir -p "$data/files" "$data/database"

docker compose up --detach --wait
docker compose restart app >/dev/null # Picks up a newly built app.

url=http://localhost:${APP_PORT:-8080}
for _ in $(seq 60); do
    if curl -fsS -o /dev/null "$url/login.html" 2>/dev/null; then
        echo "Cloud Space is running: $url"
        echo "Its data is in $data"
        exit 0
    fi
    sleep 1
done
echo "The app did not start:"
docker compose logs --tail 30 app
exit 1
