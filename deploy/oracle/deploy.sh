#!/usr/bin/env bash
# Build the backend and install it on the server (first-time setup included). Safe to re-run; this is also how you update.
#   ./deploy/oracle/deploy.sh ubuntu@<ip> ~/.ssh/neelkanth-oci      (launch.sh calls it; or use:  ./deploy/oracle/deploy.sh)
# If the new version does not become healthy, the previous one is put back automatically.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
KEY="${2:-$HOME/.ssh/neelkanth-oci}"
if [ -z "${1:-}" ]; then HOST="ubuntu@$("$ROOT/deploy/oracle/launch.sh" ip)"; else HOST="$1"; fi
SSH=(ssh -i "$KEY" -o StrictHostKeyChecking=accept-new); SCP=(scp -i "$KEY" -o StrictHostKeyChecking=accept-new -q)

echo "==> Building backend jar"
(cd "$ROOT/backend" && ./mvnw -q -DskipTests package)
JAR="$ROOT/backend/target/crm-backend-0.0.1-SNAPSHOT.jar"
[ -f "$JAR" ] || { echo "!! jar not found: $JAR" >&2; exit 1; }

echo "==> Uploading"
"${SSH[@]}" "$HOST" 'rm -rf /tmp/neelkanth-deploy && mkdir -p /tmp/neelkanth-deploy'
"${SCP[@]}" "$ROOT"/deploy/oracle/{setup.sh,neelkanth-crm.service,backup.sh,Caddyfile.template} "$HOST":/tmp/neelkanth-deploy/
"${SCP[@]}" "$JAR" "$HOST":/tmp/neelkanth-deploy/crm-backend.jar
"${SCP[@]}" "$ROOT/deploy/oracle/crm.env" "$HOST":/tmp/neelkanth-deploy/crm.env
[ -f "$ROOT/deploy/oracle/backup.env" ] && "${SCP[@]}" "$ROOT/deploy/oracle/backup.env" "$HOST":/tmp/neelkanth-deploy/backup.env

echo "==> Installing on the server"
"${SSH[@]}" "$HOST" "sudo bash -s" <<'REMOTE'
set -euo pipefail
K=/tmp/neelkanth-deploy
bash $K/setup.sh
REL=/opt/neelkanth/releases
STAMP=$(date +%Y%m%d-%H%M%S)
PREV=$(readlink -f /opt/neelkanth/current.jar 2>/dev/null || true)
install -o neelkanth -g neelkanth -m 644 $K/crm-backend.jar $REL/crm-$STAMP.jar
ln -sfn $REL/crm-$STAMP.jar /opt/neelkanth/current.jar
systemctl restart neelkanth-crm
echo "==> Waiting for the backend (database migrations run on start)"
ok=0
for i in $(seq 1 90); do curl -fs localhost:8080/actuator/health >/dev/null && { ok=1; break; }; sleep 2; done
if [ "$ok" = 1 ]; then
  echo "   healthy"
  ls -1t $REL/crm-*.jar | tail -n +6 | xargs -r rm -f   # keep the 5 newest
else
  echo "!! The new version did not become healthy. Last log lines:"; journalctl -u neelkanth-crm -n 25 --no-pager | cut -c1-220
  if [ -n "$PREV" ] && [ -f "$PREV" ]; then
    echo "!! Putting the previous version back"; ln -sfn "$PREV" /opt/neelkanth/current.jar; systemctl restart neelkanth-crm
  fi
  exit 1
fi
rm -rf $K
REMOTE
echo "==> Done"
