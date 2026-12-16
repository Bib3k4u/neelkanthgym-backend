# Backend on Oracle Cloud Always Free

One ARM server (`VM.Standard.A1.Flex`, **1 OCPU, 6 GB**, Ubuntu 24.04, 50 GB disk) in **US Midwest (Chicago)**. It runs
the Spring Boot app (Java 25, systemd), PostgreSQL 17 on the same machine, and Caddy for HTTPS at
**https://api.neelkanthgym.in**. Everything stays inside Oracle's Always Free allowance (the account also hosts another
project: together at most 4 OCPU / 24 GB / 200 GB; `launch.sh` refuses to go past that).

## First time
```bash
oci session authenticate --region us-chicago-1 --profile-name codeway   # browser sign-in, lasts 60 minutes
./deploy/oracle/make-env.sh        # builds deploy/oracle/crm.env from backend/.env (git-ignored; prints only set/EMPTY)
./deploy/oracle/launch.sh          # network + server + install + deploy; prints the public IP
```
Then in GoDaddy: **A** record `api` -> that IP (TTL 600). Caddy gets the HTTPS certificate by itself.

## Day to day
| Task | Command |
|---|---|
| Deploy a new version (builds, uploads, restarts, rolls back if unhealthy) | `./deploy/oracle/deploy.sh` |
| Change a setting | edit `deploy/oracle/crm.env`, then `./deploy/oracle/deploy.sh` |
| Shell on the server | `./deploy/oracle/launch.sh ssh` |
| SSH blocked (your IP changed) | `./deploy/oracle/launch.sh myip` |
| Logs | `launch.sh ssh 'sudo journalctl -u neelkanth-crm -f'` |
| Stop / start the server | `launch.sh stop` / `launch.sh start` |
| Delete everything (asks first) | `launch.sh destroy` |

## Notes
- **Secrets** (`crm.env`, `backup.env`) are git-ignored. The JWT secret and database password are generated on the server the
  first time and kept. Never change `JWT_SECRET` casually: it signs everyone out.
- **Database** listens on `127.0.0.1` only. The app listens on `127.0.0.1:8080`; only Caddy is exposed (80/443). SSH is open to
  the IP that ran `launch.sh` only.
- **Backups:** every night 02:30 India time (`neelkanth-backup.timer`): `pg_dump` to `/opt/neelkanth/backups` (14 kept) and a copy
  to the private bucket `neelkanthgym-backups`. The upload link in `backup.env` is write-only and expires after one year: delete
  `backup.env` and run `launch.sh` to create a new one. Restore:
  `sudo -u postgres pg_restore --clean --if-exists -d neelkanthgym_crm <file>.dump` (stop the app first).
- **Rollback:** `deploy.sh` keeps the 5 newest jars and puts the previous one back if the new one is not healthy. Database
  migrations only go forward, so write migrations that old code can still run against.
- **Browser origins:** `CORS_ALLOWED_ORIGINS` is the admin console (default `https://admin.neelkanthgym.in`; it must share the
  `neelkanthgym.in` domain because the refresh cookie is `SameSite=Strict`). `PUBLIC_CORS_ORIGINS` is the public website, and `WEBSITE_API_KEY` is the secret that website sends (header `X-Website-Key`) to read `/api/v1/public/*`; set the same value as `CRM_WEBSITE_KEY` in the website's environment.
