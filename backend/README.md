# Neelkanth Gym CRM: Backend

Spring Boot 4.2 · Java 25 · PostgreSQL 17 · Flyway · Maven. See [../docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md) for the design and [../CHECKPOINTS.md](../CHECKPOINTS.md) for progress.

## First-time setup

1. **Create the database** (your local PostgreSQL):
   ```bash
   createdb neelkanthgym_crm
   ```
2. **Create `backend/.env`** from the template and fill it in:
   ```bash
   cp .env.example .env
   ```
   - `CRM_DB_URL`, `CRM_DB_USER`, `CRM_DB_PASSWORD`: your local Postgres.
   - `JWT_SECRET`: `openssl rand -base64 48`.
   - `GOOGLE_CLIENT_IDS`: the OAuth client id(s) from Google Cloud Console (*APIs & Services > Credentials > OAuth client ID, Web application*). Add your admin site origins (for example `http://localhost:3000`) as authorised JavaScript origins.
   - `BOOTSTRAP_SUPERADMIN_EMAIL` / `_PHONE` / `_USERNAME`: the owner. Created on first start if no SuperAdmin exists; that person then signs in with that Google account and creates everyone else.
   - `BOOTSTRAP_OWNER_EMAIL` / `_NAME` / `_PHONE`: the gym owner, a second SuperAdmin who is marked as the owner (the one person the website calls the owner). Created once, on the first start after this is set, when nobody has that email yet; an existing owner title moves to them.
3. **Run:**
   ```bash
   mvn spring-boot:run
   ```
   Flyway creates all tables on first start. Swagger UI (local profile only): http://localhost:8080/swagger-ui.html. Health: http://localhost:8080/actuator/health.

## Tests

Integration tests use a throwaway PostgreSQL on port **54329** (no Docker, your main DB is untouched):

```bash
scripts/test-db.sh start     # once per session
./mvnw verify
scripts/test-db.sh stop
```

## Moving to a hosted database later

Change only `CRM_DB_URL`, `CRM_DB_USER` and `CRM_DB_PASSWORD`. On startup Flyway applies every migration in `src/main/resources/db/migration` to the new database. Never edit a migration that has been applied anywhere; add a new `V<n>__*.sql` instead.

## Production profile notes

- Run without the `local` profile: Swagger is off and the refresh cookie is `Secure`.
- Set `CORS_ALLOWED_ORIGINS=https://admin.neelkanthgym.in`.
- If the API sits behind a proxy and you want real client IPs in session records, set `server.forward-headers-strategy=framework`.
