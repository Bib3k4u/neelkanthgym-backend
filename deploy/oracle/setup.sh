#!/usr/bin/env bash
# One-time (and safe to re-run) setup of the CRM server: Ubuntu 24.04 ARM on Oracle Cloud. Run as root by deploy.sh.
#   Installs Java 25, PostgreSQL 17, Caddy (HTTPS), nightly backups, security updates. Never prints secrets.
set -euo pipefail
KIT="$(cd "$(dirname "$0")" && pwd)"
export DEBIAN_FRONTEND=noninteractive
say() { echo "==> $*"; }

say "Waiting for the new server to finish its own first-boot updates (it holds the package lock)"
command -v cloud-init >/dev/null && cloud-init status --wait >/dev/null 2>&1 || true
for _ in $(seq 1 120); do
  fuser /var/lib/dpkg/lock-frontend /var/lib/apt/lists/lock /var/lib/dpkg/lock >/dev/null 2>&1 || break
  sleep 5
done
echo 'DPkg::Lock::Timeout "600";' > /etc/apt/apt.conf.d/90neelkanth-lock-timeout

# a half-written Caddy repository file from an earlier failed run would break every apt command
command -v caddy >/dev/null || rm -f /etc/apt/sources.list.d/caddy-stable.list

say "Base packages"
apt-get update -qq
apt-get install -y -qq curl gnupg ca-certificates python3 openssl iptables-persistent unattended-upgrades >/dev/null

say "Host firewall: open 80 and 443"
# Oracle's Ubuntu image ships iptables rules that reject everything except SSH, on top of the cloud security list.
for port in 80 443; do
  iptables -C INPUT -p tcp --dport "$port" -m state --state NEW -j ACCEPT 2>/dev/null \
    || iptables -I INPUT 5 -p tcp --dport "$port" -m state --state NEW -j ACCEPT
done
netfilter-persistent save >/dev/null

say "Swap (2 GB) as headroom"
if ! swapon --show | grep -q /swapfile; then
  fallocate -l 2G /swapfile && chmod 600 /swapfile && mkswap /swapfile >/dev/null && swapon /swapfile
  grep -q '/swapfile' /etc/fstab || echo '/swapfile none swap sw 0 0' >> /etc/fstab
fi

say "Java 25 (Temurin)"
if ! command -v java >/dev/null || ! java -version 2>&1 | grep -q 'version "25'; then
  install -d -m 755 /etc/apt/keyrings
  curl -fsSL https://packages.adoptium.net/artifactory/api/gpg/key/public | gpg --dearmor --yes -o /etc/apt/keyrings/adoptium.gpg
  echo "deb [signed-by=/etc/apt/keyrings/adoptium.gpg] https://packages.adoptium.net/artifactory/deb $(. /etc/os-release; echo "$VERSION_CODENAME") main" > /etc/apt/sources.list.d/adoptium.list
  apt-get update -qq
  apt-get install -y -qq temurin-25-jre >/dev/null
fi
java -version 2>&1 | head -1

say "PostgreSQL 17"
if ! command -v psql >/dev/null || ! psql --version | grep -q ' 17\.'; then
  apt-get install -y -qq postgresql-common >/dev/null
  /usr/share/postgresql-common/pgdg/apt.postgresql.org.sh -y >/dev/null
  apt-get install -y -qq postgresql-17 >/dev/null
fi
# Tuned for a 6 GB machine shared with the app; listens on this machine only.
cat > /etc/postgresql/17/main/conf.d/neelkanth.conf <<'PGCONF'
listen_addresses = '127.0.0.1'
max_connections = 50
shared_buffers = 768MB
effective_cache_size = 3GB
work_mem = 16MB
maintenance_work_mem = 128MB
wal_compression = on
log_min_duration_statement = 500
timezone = 'UTC'
PGCONF
systemctl enable --now postgresql >/dev/null
systemctl restart postgresql

say "Service user and folders"
id neelkanth &>/dev/null || useradd --system --home-dir /opt/neelkanth --shell /usr/sbin/nologin neelkanth
mkdir -p /opt/neelkanth/releases /opt/neelkanth/backups
chown neelkanth:neelkanth /opt/neelkanth /opt/neelkanth/releases
chown postgres:postgres /opt/neelkanth/backups && chmod 700 /opt/neelkanth/backups

say "Config (/opt/neelkanth/crm.env): your settings plus secrets generated here, kept across deploys"
ENVF=/opt/neelkanth/crm.env
touch "$ENVF"; chown neelkanth:neelkanth "$ENVF"; chmod 600 "$ENVF"
python3 - "$ENVF" "$KIT/crm.env" <<'PY'
import os, re, secrets, sys
target, incoming = sys.argv[1], sys.argv[2]
def read(p):
    out = {}
    if os.path.exists(p):
        for line in open(p):
            line = line.rstrip("\n")
            if line and not line.startswith("#") and "=" in line:
                k, v = line.split("=", 1); out[k] = v
    return out
cur, new = read(target), read(incoming)
cur.update({k: v for k, v in new.items() if v != ""})           # your settings win
cur.setdefault("JWT_SECRET", secrets.token_urlsafe(48))            # generated once, never changes (changing it signs everyone out)
cur.setdefault("CRM_DB_PASSWORD", secrets.token_hex(24))
cur["CRM_DB_URL"] = "jdbc:postgresql://127.0.0.1:5432/neelkanthgym_crm"
cur["CRM_DB_USER"] = "crm"
cur["SERVER_ADDRESS"] = "127.0.0.1"                                # only Caddy can reach the app
cur["SERVER_PORT"] = "8080"
cur["SERVER_FORWARD_HEADERS_STRATEGY"] = "native"                  # real client IPs behind Caddy
with open(target, "w") as f:
    f.write("# Managed by deploy.sh. Secrets here were generated on the server.\n")
    for k in sorted(cur): f.write(f"{k}={cur[k]}\n")
PY
chown neelkanth:neelkanth "$ENVF"; chmod 600 "$ENVF"

say "Database and user"
PW="$(grep '^CRM_DB_PASSWORD=' "$ENVF" | cut -d= -f2-)"
runuser -u postgres -- psql -v ON_ERROR_STOP=1 -q -d postgres <<SQL
DO \$\$ BEGIN
  IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'crm') THEN CREATE ROLE crm LOGIN; END IF;
END \$\$;
ALTER ROLE crm PASSWORD '$PW';
SQL
runuser -u postgres -- psql -tAc "SELECT 1 FROM pg_database WHERE datname='neelkanthgym_crm'" | grep -q 1 \
  || runuser -u postgres -- createdb -O crm -E UTF8 neelkanthgym_crm

say "App service"
install -m 644 "$KIT/neelkanth-crm.service" /etc/systemd/system/neelkanth-crm.service

say "HTTPS: Caddy"
rm -f /etc/apt/sources.list.d/caddy-stable.list.save
if ! command -v caddy >/dev/null; then
  curl -fsSL https://dl.cloudsmith.io/public/caddy/stable/gpg.key | gpg --dearmor --yes -o /usr/share/keyrings/caddy-stable-archive-keyring.gpg
  echo "deb [signed-by=/usr/share/keyrings/caddy-stable-archive-keyring.gpg] https://dl.cloudsmith.io/public/caddy/stable/deb/debian any-version main" > /etc/apt/sources.list.d/caddy-stable.list
  apt-get update -qq
  apt-get install -y -qq caddy >/dev/null
fi
install -m 644 "$KIT/Caddyfile.template" /etc/caddy/Caddyfile
systemctl enable caddy >/dev/null 2>&1
systemctl reload caddy 2>/dev/null || systemctl restart caddy

say "Nightly backup at 02:30 India time, 14 kept here and a copy sent off the server"
install -m 750 "$KIT/backup.sh" /opt/neelkanth/backup.sh
[ -f "$KIT/backup.env" ] && install -m 600 "$KIT/backup.env" /opt/neelkanth/backup.env
cat > /etc/systemd/system/neelkanth-backup.service <<'UNIT'
[Unit]
Description=Neelkanth CRM database backup
[Service]
Type=oneshot
ExecStart=/opt/neelkanth/backup.sh
UNIT
cat > /etc/systemd/system/neelkanth-backup.timer <<'UNIT'
[Unit]
Description=Nightly Neelkanth CRM database backup
[Timer]
OnCalendar=*-*-* 21:00:00 UTC
Persistent=true
[Install]
WantedBy=timers.target
UNIT

say "Hardening: capped logs, security updates (reboot only at 02:30 IST when needed), no rpcbind"
mkdir -p /etc/systemd/journald.conf.d
printf '[Journal]\nSystemMaxUse=300M\nMaxRetentionSec=2week\n' > /etc/systemd/journald.conf.d/neelkanth.conf
systemctl restart systemd-journald
printf 'Unattended-Upgrade::Automatic-Reboot "true";\nUnattended-Upgrade::Automatic-Reboot-Time "21:00";\n' > /etc/apt/apt.conf.d/52neelkanth-unattended
systemctl enable --now unattended-upgrades >/dev/null 2>&1 || true
systemctl disable --now rpcbind.service rpcbind.socket >/dev/null 2>&1 || true

systemctl daemon-reload
systemctl enable neelkanth-crm neelkanth-backup.timer >/dev/null 2>&1
systemctl start neelkanth-backup.timer
say "Setup done"
