#!/bin/bash
# Tests and builds the app in Docker, then installs it on the VM.
# Run on your computer: deploy/deploy.sh ubuntu@VM_ADDRESS
set -euo pipefail

vm=${1:?Usage: deploy/deploy.sh ubuntu@VM_ADDRESS}
cd "$(dirname "$0")/.."

deploy/build.sh
scp target/cloud-space-*.jar "$vm:app.jar"
ssh "$vm" 'sudo install -m 644 app.jar /opt/cloud-space/app.jar && rm app.jar && sudo systemctl restart cloud-space
for i in $(seq 60); do
    curl -fsS -o /dev/null http://127.0.0.1:8080/login.html 2>/dev/null && echo "The app is running" && exit 0
    sleep 1
done
echo "The app did not start:"; sudo journalctl -u cloud-space -n 40 --no-pager; exit 1'
