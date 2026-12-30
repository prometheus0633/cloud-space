#!/bin/bash
# Prepares a new Ubuntu VM. Run on the VM: sudo bash setup-vm.sh your-name.duckdns.org
# Safe to run again: it keeps an existing password, database and files.
set -euo pipefail

domain=${1:?Usage: sudo bash setup-vm.sh DOMAIN}
here=$(cd "$(dirname "$0")" && pwd)

export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y openjdk-21-jre-headless postgresql caddy rclone iptables-persistent

id cloud &>/dev/null || useradd --system --home-dir /opt/cloud-space --shell /usr/sbin/nologin cloud
install -d /opt/cloud-space
install -d -o cloud -g cloud -m 700 /var/cloud/storage

if [[ ! -f /etc/cloud-space.env ]]; then
    (umask 077; cat > /etc/cloud-space.env <<ENV
DB_PASSWORD=$(openssl rand -hex 24)
STORAGE_DIR=/var/cloud/storage
DEFAULT_QUOTA=500MB
SIGNUP_OPEN=false
BACKUP_REMOTE=
ENV
    )
fi
source /etc/cloud-space.env

systemctl enable --now postgresql
runuser -u postgres -- psql -v ON_ERROR_STOP=1 -v password="$DB_PASSWORD" <<'SQL'
SELECT 'CREATE ROLE cloud LOGIN' WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'cloud') \gexec
ALTER ROLE cloud PASSWORD :'password';
SELECT 'CREATE DATABASE cloud OWNER cloud' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'cloud') \gexec
SQL

# Oracle's Ubuntu images block everything but SSH, on top of the rules in the Oracle console.
for port in 80 443; do
    iptables -C INPUT -p tcp --dport "$port" -j ACCEPT 2>/dev/null || iptables -I INPUT -p tcp --dport "$port" -j ACCEPT
done
netfilter-persistent save

cat > /etc/caddy/Caddyfile <<CADDY
$domain {
    header Strict-Transport-Security "max-age=31536000"
    reverse_proxy 127.0.0.1:8080
}
CADDY

install -m 755 "$here/backup.sh" /opt/cloud-space/backup.sh
install -m 644 "$here"/cloud-space.service "$here"/cloud-space-backup.{service,timer} /etc/systemd/system/
systemctl daemon-reload
systemctl enable cloud-space
systemctl enable --now caddy
systemctl reload caddy

echo "The VM is ready. Next, send the app to it with deploy/deploy.sh"
