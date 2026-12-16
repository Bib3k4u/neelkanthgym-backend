# Architecture: High-Level and Low-Level Design

Backend for the Neelkanth Gym CRM. Product behaviour is defined in [PRODUCT_SPEC.md](PRODUCT_SPEC.md); progress is tracked in [../CHECKPOINTS.md](../CHECKPOINTS.md).

---

## 1. High-Level Design (HLD)

### 1.1 System context

```
                         Staff (browser)                       Visitors (browser)
                               |                                       |
                 https://admin.neelkanthgym.in            https://neelkanthgym.in
                      (CRM UI, built later)                 (existing Next.js site)
                               |                                       |
                               |  JWT (Authorization)                   |  public, read-only
                               |  refresh cookie                        |  (no login)
                               v                                       v
                    +------------------------------------------------------------+
                    |            https://api.neelkanthgym.in                      |
                    |            Spring Boot 4.2 modular monolith                 |
                    |   /api/v1/**  (staff API)       /api/v1/public/**  (site)   |
                    +-----------------+----------------------+-------------------+
                                      |                      |
                          JDBC (HikariCP)               HTTPS (CP10)
                                      v                      v
                              PostgreSQL 17           Cloudinary (images)
                          (Flyway-managed schema)

        Staff sign-in:  browser --Google Identity--> Google --ID token--> API (verifies via Google's public keys)
```

### 1.2 Key decisions

| Concern | Decision | Why |
|---|---|---|
| Deployable shape | **One Spring Boot app (modular monolith)** | ~1,000 members per branch and a handful of branches do not justify microservices. One process is cheaper, simpler to run and easy to split later because modules talk through services and events, not each other's tables |
| Persistence | PostgreSQL, **Flyway** for every schema change, Hibernate `ddl-auto=validate` | The same migrations run on any database (local now, hosted later). Hibernate can never silently alter the schema |
| Auth | Google sign-in -> own **JWT access token (15 min)** + **rotating refresh token** in an HttpOnly cookie | No passwords to store or leak. Short-lived tokens limit damage. Refresh reuse is detected and the session family revoked |
| Authorization | **Permissions** (actions) resolved from **roles + per-person overrides**, plus **location scoping** | The spec needs "Location Admin may sell but not void"; role names alone cannot express that |
| Revocation | Principal (roles/locations/permissions) is loaded per request from a 30 s in-process cache that is **evicted on change** | Deactivating someone takes effect immediately without a token blacklist |
| Money | Integer **paise** (`bigint`) | No floating point rounding in accounting |
| Time | `timestamptz`, UTC in the DB, IST at the edges | Correct across daylight/zone changes and exports |
| IDs | **UUID v7** (time-ordered) | No guessable ids; inserts stay index-friendly |
| Errors | RFC 9457 `application/problem+json` with stable `code` and `requestId` | Clients can branch on `code`; support can trace by request id |
| Files | Cloudinary; DB stores only url and public id | No binary data in Postgres, CDN delivery, automatic WebP |
| Caching | Caffeine, in-process | Single instance; swap for a shared cache only if the app is ever scaled to several instances |

### 1.3 Scalability and capacity

Target: about 1,000 members per location, a few locations, tens of staff. That is tiny for PostgreSQL; the design makes sure it stays fast and safe rather than adding machinery:

- **Every list is paginated** (page size capped at 100) with server-chosen sorting.
- **Indexes** are planned with each table (phone, location + expiry, location + paid date). `EXPLAIN` checks happen in CP8 against generated data.
- **No lazy-loading surprises:** `open-in-view=false`, DTOs built inside the transaction, `default_batch_fetch_size` on, element collections batch-fetched.
- **Connection pool** (HikariCP) bounded at 10 by default; **virtual threads** enabled so request threads never block the pool needlessly.
- **Writes that must not race** (receipt numbers, one active membership per person) use database constraints and row locks, not application checks alone (CP7).
- **Stateless API**: any number of instances can run behind a load balancer if ever needed (the only in-process state is the 30 s permission cache).

### 1.4 Security model

- All endpoints require a valid bearer token except sign-in, refresh, logout, health, and `/api/v1/public/**` (website content only, no member data).
- Authorization is enforced **on the server in the service layer** (`@PreAuthorize` for the action, `AccessPolicy` for the location). The UI hiding a button is never the control.
- Refresh cookie: `HttpOnly`, `Secure`, `SameSite=Strict`, path `/api/v1/auth`; refresh/logout also reject a browser `Origin` that is not allow-listed.
- CORS allows only configured admin origins. Security headers are on by default.
- Secrets only from environment variables; the app **refuses to start** with a missing or short JWT secret.
- Staff can only sign in if SuperAdmin already created them (no self-registration) and the Google email is verified.
- Every state change writes an **audit row** in the same transaction.

### 1.5 Deployment view (to be finalised in CP12)

```
Browser -> admin.neelkanthgym.in (static/Next app)   -> api.neelkanthgym.in (Spring Boot jar/container) -> PostgreSQL
Browser -> neelkanthgym.in (existing site on its current host) -> api.neelkanthgym.in/api/v1/public/**
```

Database moves are a configuration change: point `CRM_DB_URL`/`CRM_DB_USER`/`CRM_DB_PASSWORD` at the hosted database and start the app; Flyway creates or upgrades the schema automatically.

---

## 2. Low-Level Design (LLD)

### 2.1 Package structure (package-by-feature)

```
com.neelkanthgym.crm
├── CrmBackendApplication
├── common/            shared kit, depends on nothing else in the app
│   ├── entity/        BaseEntity (UUID v7, audit stamps, @Version)
│   ├── error/         ApiException, ErrorCode, GlobalExceptionHandler
│   ├── util/          PhoneNumbers, UuidV7
│   └── web/           RequestIdFilter, PageResponse, Paging
├── config/            AppProperties (typed, validated), JpaConfig, CacheConfig
├── security/          Role, Permission, RolePermissions, StaffPrincipal, CurrentUser,
│                      AccessPolicy, JwtService, SecurityConfig, PrincipalProvider (port)
├── audit/             AuditService (append-only trail)
├── location/          entity, repository, DTOs, service, controller
├── staff/             entity, repository, specifications, DTOs, service, controller,
│                      StaffPrincipalService (implements PrincipalProvider)
├── auth/              Google verifier (port + adapter), refresh tokens, AuthService, controller
├── plan/              plans, per-location prices, fees, PricingService (lookup for sales)
├── person/            leads, trials, members: entity, specifications (search), PersonService
│                      (visibility rules), PersonActivityStore (trials, transfers, notes via JdbcClient)
├── membership/        sell, renew, extend; date rules (MembershipDates), person snapshot kept in sync
├── payment/           payments, gap-free receipt numbers, void/reversal
├── dashboard/         counts and collections (grouped SQL, scoped by location)
├── importer/          bulk entry of existing members: dry run, commit, rollback by batch
├── media/             MediaStorage port + Cloudinary adapter (signed browser uploads, signature
│                      verification, CDN URLs, best-effort delete), upload-ticket endpoint
└── website/           gallery, notices, and the public read-only API for the website
```

**Dependency rules** (kept one-directional):

- `common` and `security` do not depend on feature packages. `security` reaches staff data only through the `PrincipalProvider` port, which `staff` implements.
- Feature packages may call another feature's **service** (e.g. `staff -> location`), never its repository or entities.
- Cross-cutting reactions use **events** (`StaffAccessChangedEvent`: `staff` publishes, `auth` revokes sessions, `staff` evicts the cache) so modules stay decoupled.

### 2.2 Layering inside a feature

```
Controller   HTTP only: parse/validate request DTO, @PreAuthorize(action), call service, return DTO
   |
Service      business rules, transactions, location scoping, audit, events. Returns DTOs, never entities
   |
Repository   Spring Data JPA; Specifications for filtered search
   |
Entity       persistence model (JPA); small domain helpers (e.g. Staff.canSignIn())
```

DTOs are Java **records** with Bean Validation annotations; entities never cross the controller boundary.

### 2.3 Authorization flow

```
Request --> RequestIdFilter --> Bearer JWT verified (signature, expiry, issuer)
        --> StaffJwtAuthenticationConverter: sub=staffId --> PrincipalProvider (30 s cache)
              |-- not active / deleted / login disabled  --> 401
              '-- StaffPrincipal{roles, locationIds, permissions} --> authorities
        --> Controller @PreAuthorize("hasAuthority('X')")          (may this person do X at all?)
        --> Service: AccessPolicy.requireLocation(locationId)       (may they do it HERE?)
```

Permissions are defined once in `Permission`; `RolePermissions` holds role defaults; `staff_permission_override` rows add or remove actions for one person. SuperAdmin passes every location check; others only pass for assigned locations.

### 2.4 Authentication flow

```
1. Browser gets a Google ID token (Google Identity Services).
2. POST /api/v1/auth/google {idToken}
     GoogleTokenVerifier: signature (Google JWKS), exp, iss, aud = our client id, email_verified
     StaffService.authenticateByEmail: email matches an ACTIVE, login-enabled, non-deleted staff
   -> 200 {accessToken (15 min), staff} + Set-Cookie crm_refresh (30 d, HttpOnly)
3. API calls: Authorization: Bearer <accessToken>
4. POST /api/v1/auth/refresh (cookie): old token revoked, new one issued (same family)
     old token presented again  => whole family revoked (theft detection)
5. POST /api/v1/auth/logout: family revoked, cookie cleared
Staff deactivated / deleted / login disabled => all their refresh tokens revoked in the same transaction.
```

### 2.5 Data model (implemented so far)

```
location(id, name UQ, code UQ, address_line, city, state, pincode, phone, whatsapp_number, email,
         map_link, map_embed_url, active, + audit cols, version)

staff(id, username, phone, email, full_name, photo_url, photo_public_id, bio,
      show_on_website, website_title, website_order, login_enabled, active, last_login_at, deleted_at, + audit cols, version)
   partial UNIQUE (live rows only): username, phone, lower(email)
   CHECK: login_enabled => email IS NOT NULL
staff_role(staff_id, role)            staff_location(staff_id, location_id)
staff_permission_override(staff_id, permission, granted)

gallery_image(id, public_id UQ, width, height, bytes, format, caption, alt_text,
              location_id NULL = every branch, position, published, + audit cols, version)
notice(id, location_id NULL = every branch, title, body, kind, starts_on, ends_on NULL = open ended,
       published, published_at, published_by, + audit cols, version)

refresh_token(id, staff_id, family_id, token_hash UQ, issued_at, expires_at, revoked_at, user_agent, ip_address)
audit_log(id, occurred_at, actor_id, action, entity_type, entity_id, location_id, before_state jsonb, after_state jsonb, request_id)
```

Business invariants are enforced twice: in the service (clear error messages) and in the database (constraints), so a bug or a race cannot corrupt data.

### 2.6 Conventions

| Topic | Convention |
|---|---|
| URLs | `/api/v1/<resource>`; plural nouns; actions as `POST /{id}/<verb>` only when not CRUD |
| Methods | `GET` read, `POST` create/action, `PUT` replace, `DELETE` soft delete |
| Errors | `application/problem+json`: `{status, title, detail, code, requestId, errors?}` |
| Lists | `?page=&size=` -> `{content, page, size, totalElements, totalPages}`; size <= 100 |
| Validation | Bean Validation on DTOs for shape; services for business rules (HTTP 422) |
| Naming | tables/columns `snake_case`; migrations `V<n>__<description>.sql`, never edited after merge |
| Money / phone / time | paise / E.164 / `Instant` (UTC) |
| Deletes | soft delete for people; payments and audit rows are never deleted |
| Concurrency | `@Version` optimistic locking on entities; row locks where ordering matters |
| Tests | unit tests for pure rules; integration tests (MockMvc + real PostgreSQL) for every endpoint and guard |

### 2.7 Migrations and environments

- `db/migration/V*.sql` is the only schema authority; applied automatically at startup (`flyway.validate-on-migrate`).
- **Local:** your PostgreSQL via `.env` (`CRM_DB_URL`, `CRM_DB_USER`, `CRM_DB_PASSWORD`).
- **Tests:** a throwaway cluster on port 54329 (`backend/scripts/test-db.sh`), so no Docker is required and your real data is never touched.
- **Hosted database later:** change the three `DB_*` variables; nothing else. Optionally run migrations separately in CI with the same scripts.

## Money flow (CP7 to CP9)

- `person` stays free of money code. When a day-pass fee is taken it publishes `TrialFeeCollectedEvent`; `payment` listens and writes the payment. When a payment is voided `payment` publishes `PaymentVoidedEvent`; `membership` listens and cancels the membership. Events are synchronous and run inside the same transaction, so a sale, its payment and the person's snapshot commit or roll back together.
- A sale takes a row lock on the person (`SELECT ... FOR UPDATE`) before reading anything, so two counters selling to the same person queue up instead of overlapping.
- Receipt numbers come from `receipt_counter` (one row per location and financial year, upsert-returning), inside the sale transaction, so they are gap-free even under parallel sales. Voids get their own number.
- Imported rows are marked `legacy` with an `import_batch_id` and carry no receipt number; their payment is excluded from revenue unless an amount was typed.


## Media and website content (CP10, CP11)

- **Uploads never pass through the CRM.** The browser gets a signed ticket (`/api/v1/media/upload-ticket`), posts the file to Cloudinary, then gives the CRM the receipt (`public_id`, `version`, `signature`). `CloudinaryMediaStorage` recomputes `sha1("public_id=…&version=…" + api_secret)` and checks the folder prefix, so only files that really went to Cloudinary for that purpose can be attached.
- **The database stores only the public id.** Delivery URLs are built from it (`res.cloudinary.com/<cloud>/image/upload/f_auto,q_auto,<size>/<public_id>`), so a size or CDN change needs no data migration. Replaced or deleted images are removed from Cloudinary on a best-effort basis; only ids under `neelkanthgym/staff|gallery/` can ever be deleted.
- **No credentials, no problem.** `CLOUDINARY_URL` is optional; without it `MediaStorage.configured()` is false, uploads answer 503 `MEDIA_NOT_CONFIGURED` and everything else runs.
- **Who can change what.** Branch content (photos, notices) belongs to that branch's admins; content for every branch (`location_id` null) belongs to the SuperAdmin. `WebsiteScope` applies this on every write; permissions `WEBSITE_MANAGE` and `NOTICE_MANAGE` gate the endpoints.
- **Public API** (`/api/v1/public/**`, no staff sign-in but guarded by a shared key: `PublicSiteKeyFilter` requires header `X-Website-Key` equal to `WEBSITE_API_KEY`, compared in constant time, and answers 401 to everyone when no key is configured. The website calls it from its server so the key never reaches a browser): read-only DTOs built for the website that carry no ids, phones, emails or member data, a short `Cache-Control`, and their own CORS rule (GET only, no credentials, `PUBLIC_CORS_ORIGINS`) registered ahead of the admin rule.
