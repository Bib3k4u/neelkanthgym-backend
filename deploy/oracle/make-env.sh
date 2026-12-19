#!/usr/bin/env bash
# Builds deploy/oracle/crm.env (git-ignored) for the server from your local backend/.env, without printing any value.
# It copies only the settings that belong in production; the database password and JWT secret are generated on the server.
#   ./deploy/oracle/make-env.sh                      admin console on https://admin.neelkanthgym.in
#   ADMIN_ORIGIN=https://other.example ./deploy/oracle/make-env.sh
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SRC="$ROOT/backend/.env"; OUT="$ROOT/deploy/oracle/crm.env"
ADMIN_ORIGIN="${ADMIN_ORIGIN:-https://admin.neelkanthgym.in}"
[ -f "$SRC" ] || { echo "!! $SRC not found" >&2; exit 1; }
get() { grep -E "^$1=" "$SRC" | tail -1 | cut -d= -f2- || true; }
# Cloudinary's copy button gives "CLOUDINARY_URL=cloudinary://...": drop a repeated name and any quotes.
cloud() { local v; v="$(get CLOUDINARY_URL)"; while [[ "$v" == CLOUDINARY_URL=* ]]; do v="${v#CLOUDINARY_URL=}"; done; v="${v%\"}"; v="${v#\"}"; v="${v%\'}"; v="${v#\'}"; printf '%s' "$v"; }
# The website's shared key is kept across runs (changing it means updating the website's env too).
KEY="$(grep -E '^WEBSITE_API_KEY=' "$OUT" 2>/dev/null | tail -1 | cut -d= -f2- || true)"
[ -n "$KEY" ] || KEY="$(openssl rand -hex 24)"
umask 077
{
  echo "# Production settings for the CRM server (git-ignored). Edit, then run deploy.sh."
  echo "GOOGLE_CLIENT_IDS=$(get GOOGLE_CLIENT_IDS)"
  echo "BOOTSTRAP_SUPERADMIN_EMAIL=$(get BOOTSTRAP_SUPERADMIN_EMAIL)"
  echo "BOOTSTRAP_SUPERADMIN_PHONE=$(get BOOTSTRAP_SUPERADMIN_PHONE)"
  echo "BOOTSTRAP_SUPERADMIN_USERNAME=$(get BOOTSTRAP_SUPERADMIN_USERNAME)"
  echo "BOOTSTRAP_OWNER_EMAIL=$(get BOOTSTRAP_OWNER_EMAIL)"
  echo "BOOTSTRAP_OWNER_NAME=$(get BOOTSTRAP_OWNER_NAME)"
  echo "BOOTSTRAP_OWNER_PHONE=$(get BOOTSTRAP_OWNER_PHONE)"
  echo "CLOUDINARY_URL=$(cloud)"
  echo "CORS_ALLOWED_ORIGINS=$ADMIN_ORIGIN"
  echo "PUBLIC_CORS_ORIGINS=https://neelkanthgym.in,https://www.neelkanthgym.in"
  echo "WEBSITE_API_KEY=$KEY"
} > "$OUT"
chmod 600 "$OUT"
echo "Wrote $OUT. Which settings have a value:"
while IFS='=' read -r k v; do case "$k" in \#*|"") ;; *) printf '  %-32s %s\n' "$k" "$([ -n "$v" ] && echo set || echo EMPTY)";; esac; done < "$OUT"
