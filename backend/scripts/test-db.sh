#!/usr/bin/env bash
# Throwaway local PostgreSQL for integration tests (no Docker needed).
#   scripts/test-db.sh start   - create (first time) and start a cluster on port 54329
#   scripts/test-db.sh stop    - stop it
#   scripts/test-db.sh reset   - stop and delete it
# Uses the Homebrew PostgreSQL binaries; does not touch your main local Postgres on 5432.
set -euo pipefail

PG_BIN="${PG_BIN:-$(brew --prefix postgresql@17 2>/dev/null)/bin}"
DIR="${TEST_DB_DIR:-$(cd "$(dirname "$0")/.." && pwd)/.testdb}"
PORT="${TEST_DB_PORT:-54329}"

case "${1:-}" in
  start)
    if [ ! -d "$DIR" ]; then
      "$PG_BIN/initdb" -D "$DIR" -U crm_test --auth=trust >/dev/null
    fi
    if ! "$PG_BIN/pg_ctl" -D "$DIR" status >/dev/null 2>&1; then
      "$PG_BIN/pg_ctl" -D "$DIR" -o "-p $PORT -k /tmp -c listen_addresses=localhost" -l "$DIR/server.log" -w start >/dev/null
    fi
    "$PG_BIN/psql" -h localhost -p "$PORT" -U crm_test -d postgres -tc \
      "SELECT 1 FROM pg_database WHERE datname='crm_test'" | grep -q 1 \
      || "$PG_BIN/createdb" -h localhost -p "$PORT" -U crm_test crm_test
    echo "Test DB ready: jdbc:postgresql://localhost:$PORT/crm_test (user crm_test)"
    ;;
  stop)
    "$PG_BIN/pg_ctl" -D "$DIR" -m fast stop || true
    ;;
  reset)
    "$PG_BIN/pg_ctl" -D "$DIR" -m immediate stop >/dev/null 2>&1 || true
    rm -rf "$DIR"
    echo "Test DB removed"
    ;;
  *)
    echo "usage: $0 {start|stop|reset}" >&2
    exit 1
    ;;
esac
