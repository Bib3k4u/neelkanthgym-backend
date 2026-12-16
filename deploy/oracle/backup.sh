#!/usr/bin/env bash
# Dump the CRM database, keep the 14 newest here, and send a copy to the private Oracle Object Storage bucket.
set -euo pipefail
DIR=/opt/neelkanth/backups
FILE="$DIR/crm-$(date +%Y%m%d-%H%M).dump"
runuser -u postgres -- pg_dump -Fc neelkanthgym_crm > "$FILE"
chmod 600 "$FILE"
[ -s "$FILE" ] || { echo "backup is empty" >&2; rm -f "$FILE"; exit 1; }
ls -1t "$DIR"/crm-*.dump | tail -n +15 | xargs -r rm -f
echo "backup $FILE ($(du -h "$FILE" | cut -f1))"
if [ -f /opt/neelkanth/backup.env ]; then
  # shellcheck disable=SC1091
  . /opt/neelkanth/backup.env
  if curl -fsS --max-time 300 -T "$FILE" "${BACKUP_PAR_URL}$(basename "$FILE")" >/dev/null; then
    echo "copied off the server"
  else
    echo "WARNING: could not copy the backup off the server (the local copy is kept)" >&2
    exit 1
  fi
fi
