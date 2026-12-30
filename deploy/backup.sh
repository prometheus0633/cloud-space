#!/bin/bash
# Copies the database and the files to the rclone remote in BACKUP_REMOTE. Runs daily as root.
set -euo pipefail

source /etc/cloud-space.env
: "${BACKUP_REMOTE:?Set BACKUP_REMOTE in /etc/cloud-space.env, see deploy/README.md}"

today=$(date +%F)
keep_from=$(date -d '30 days ago' +%F)
dump=$(mktemp --suffix=.dump)
trap 'rm -f "$dump"' EXIT

# Database first: a file uploaded meanwhile is then only an extra copy, never a missing one.
runuser -u postgres -- pg_dump --format=custom cloud > "$dump"
rclone copyto "$dump" "$BACKUP_REMOTE/database/$today.dump"

# Files deleted from the app stay in deleted/ for 30 days.
rclone sync /var/cloud/storage "$BACKUP_REMOTE/files" --backup-dir "$BACKUP_REMOTE/deleted/$today" --exclude 'upload-*.tmp'

rclone lsf "$BACKUP_REMOTE/database" --files-only | while read -r name; do
    [[ "${name%.dump}" < "$keep_from" ]] && rclone deletefile "$BACKUP_REMOTE/database/$name"
done || true
rclone lsf "$BACKUP_REMOTE/deleted" --dirs-only 2>/dev/null | while read -r name; do
    [[ "${name%/}" < "$keep_from" ]] && rclone purge "$BACKUP_REMOTE/deleted/${name%/}"
done || true

echo "Backup $today finished"
