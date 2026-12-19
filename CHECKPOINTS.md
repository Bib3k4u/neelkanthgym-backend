# Neelkanth Gym CRM Backend: Checkpoints

Living progress file. Work proceeds **one checkpoint at a time**. A checkpoint is done only when its **Definition of Done (DoD)** is met: code compiles, tests pass, migrations apply cleanly on an empty database, and the checklist below is ticked.

- Product requirements: [docs/PRODUCT_SPEC.md](docs/PRODUCT_SPEC.md)
- Architecture (HLD/LLD): [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- Code lives in [backend/](backend/)

**Status legend:** ⬜ not started · 🟨 in progress · ✅ done

## Locked decisions (tech and product)

| Area | Decision |
|---|---|
| Language / framework | Java 25 (LTS), Spring Boot 4.2, Maven |
| Database | PostgreSQL 17 (local now, hosted later). **Flyway** migrations are the only way the schema changes; Hibernate is set to `validate` |
| Architecture | Modular monolith, package-by-feature, layered (controller → service → repository), one deployable |
| Auth | Staff sign in with **Google** (ID token verified server-side) → app issues its own short-lived JWT + rotating refresh token. No passwords |
| Staff creation | SuperAdmin creates staff: `username`, `phone` (required), `email` (optional). Login needs an email (the Google account), so **enabling login requires an email** |
| Roles | `SUPER_ADMIN`, `LOCATION_ADMIN`, `TRAINER` (a person can hold several) |
| Phone numbers | **Unique** across members, and unique across staff |
| Discount | Location Admin: up to **5%**; above that only SuperAdmin |
| Trainers | Can log in; v1 sees only the members assigned to them |
| Plans | Same plan *types* at each branch (Monthly, 3M, 6M, 12M...), **price and availability per branch** |
| Payments | Paid in full at the counter. Prices are GST-inclusive. Receipts only |
| Reminders | No WhatsApp sending yet. Expiring/expired members are **shown on the dashboard** for SuperAdmin and Location Admin |
| Files | Images (gym, trainers) go to **Cloudinary**; the DB stores only URL and public id |
| Scale target | ~1,000 members per location, a handful of locations. Everything list-like is paginated and indexed |
| Money / time / ids | Integer **paise**; `timestamptz` (UTC, shown in IST); UUID primary keys |

## Checkpoint list

| # | Checkpoint | Status |
|---|---|---|
| CP0 | Planning: spec updated, checkpoints, architecture doc | ✅ |
| CP1 | Project foundation (scaffold, config, error model, base entity, test DB, health) | ✅ |
| CP2 | Locations module + audit infrastructure | ✅ |
| CP3 | Staff, roles and permissions (RBAC) | ✅ |
| CP4 | Authentication (Google sign-in, JWT, refresh, bootstrap SuperAdmin) | ✅ |
| CP5 | Plans and per-location pricing | ✅ |
| CP6 | Members, trials and leads | ✅ |
| CP7 | Memberships, payments, receipts, void | ✅ |
| CP8 | Dashboard and expiry lists | ✅ |
| CP9 | Bulk entry of existing members (fast grid: name, phone, plan, start date, collected by, mode) | ✅ |
| CP10 | Media (Cloudinary): staff and owner photos, dynamic photo gallery, public API for the website | ✅ |
| CP11 | Notices (announcements posted by admins, shown on the website) | ✅ |
| CP12 | Hardening and delivery (rate limits, CI, Dockerfile, deploy docs, load test) | ⬜ |

## Test status (CP1-CP4)

`./mvnw verify`: **83 tests, 0 failures**, run on both PostgreSQL 17 (throwaway, port 54329) and your local PostgreSQL 18 (scratch DB, dropped afterwards). Includes a full-journey test over real HTTP (owner bootstrap, building a team, per-role visibility, live permission changes, deactivation, token-theft detection, CORS, audit trail) and a test that the real Google verifier rejects forged and malformed tokens.

## Notes and things you need to do

- **Google sign-in needs your Google OAuth client id** in `backend/.env` (`GOOGLE_CLIENT_IDS`). Tests use a fake verifier; the real verifier (`NimbusGoogleTokenVerifier`) is written to Google's published rules but has not been exercised against a live Google token yet. First real login is the check.
- **Login requires an email.** The spec said email is optional for staff; that stays true for staff who never log in, but enabling login needs an email (it is the Google account). Enforced in the service and by a database CHECK.
- **Local DB password:** your Postgres asks for a password, so `backend/.env` must hold `DB_USER`/`DB_PASSWORD`. Nothing was run against your real database yet; only against throwaway test clusters that were removed afterwards.
- **Concurrent refresh:** two tabs refreshing with the same token at the same instant will make one of them sign in again (by design, it is how token theft is detected). The frontend should serialise refresh calls.
- **Port 5433** on this machine is already used by another PostgreSQL, so the test DB uses **54329**.

---

## CP0: Planning ✅
- [x] Product spec written and updated with the latest decisions
- [x] Checkpoint file (this file)
- [x] Architecture document (HLD and LLD)

## CP1: Project foundation ✅
**Goal:** a clean, runnable skeleton that every later module follows.
- [x] Maven project in `backend/`, Java 25, Spring Boot 4.2, wrapper included
- [x] Package-by-feature layout (`common`, `config`, `security`, then one package per feature)
- [x] Profiles: `application.yml` + `local` + `test`; all secrets from environment variables; `.env.example`
- [x] Flyway wired in; `ddl-auto=validate`; `open-in-view=false`
- [x] Base entity (UUID v7 id, created/updated audit fields, optimistic lock `version`)
- [x] Global error handling (RFC 9457 `ProblemDetail`), error codes, validation messages
- [x] Request-id filter; request id in every log line and every error response
- [x] Pagination helper that caps page size
- [x] OpenAPI available in non-production profiles (springdoc, optional)
- [x] Actuator health and info
- [x] Test database script (throwaway local Postgres, no Docker needed)
- **DoD:** `./mvnw verify` passes against an empty DB; app boots; `/actuator/health` is UP. **Verified:** booted the packaged jar on an empty database; Flyway applied V1-V4, health UP, unauthenticated call returned 401 problem+json, OpenAPI and Swagger served in the `local` profile.

## CP2: Locations + audit infrastructure ✅
- [x] Migration: `location`, `audit_log`
- [x] Location CRUD (SuperAdmin), activate/deactivate, unique `code`
- [x] `AuditService` (who, what, before/after as JSON, location) usable from any module
- [x] Seed the two branches (Laxmi Nagar `LNX`, Madhu Vihar `MDV`) via migration
- **DoD:** API tests for create/update/deactivate; audit rows written.

## CP3: Staff, roles and permissions ✅
- [x] Migration: `staff`, `staff_role`, `staff_location`, `staff_permission_override`
- [x] SuperAdmin creates staff (username, phone, optional email, roles, locations, login enabled)
- [x] Staff can be updated (profile, roles, locations, permission overrides), deactivated and soft-deleted
- [x] Staff may update their own profile fields (name, photo, bio), but not their roles or access
- [x] Permission model: enum of actions + role defaults + per-person overrides; location scoping helper
- [x] Guards: cannot remove/disable/delete the last active SuperAdmin; cannot delete yourself
- [x] Partial unique indexes so deleted staff free up their username/phone/email
- **DoD:** tests for CRUD, validation (duplicate username/phone/email), guards, and permission resolution. **Verified:** 20 API tests + 5 permission unit tests.

## CP4: Authentication ✅
- [x] `POST /api/v1/auth/google` verifies the Google ID token (signature, issuer, audience, expiry, verified email)
- [x] Only an **existing, active, login-enabled** staff member whose email matches can sign in (no self-registration)
- [x] App JWT access token (15 min) and rotating refresh token (HttpOnly cookie, hashed in DB, reuse detection)
- [x] `POST /api/v1/auth/refresh`, `POST /api/v1/auth/logout`, `GET /api/v1/me`
- [x] Deactivating or deleting staff revokes their sessions immediately
- [x] First SuperAdmin created from `BOOTSTRAP_SUPERADMIN_EMAIL` on first start if no SuperAdmin exists
- [x] Security filter chain: stateless, CORS limited to the admin origin, secure headers
- **DoD:** tests with a fake Google verifier cover success, unknown email, disabled staff, token reuse, logout. **Verified:** 14 tests. **Not yet verified:** a real Google ID token (needs your `GOOGLE_CLIENT_IDS`); see Notes below.

## CP5: Plans and per-location pricing ✅
- [x] Migration V5: `plan`, `plan_location` (offered here?), `plan_price` (append-only, effective-dated), `location_fee`
- [x] Seeded plan types: Monthly (1), Quarterly (3), Half-yearly (6), Yearly (12); **not offered anywhere until priced**
- [x] SuperAdmin: create/rename/archive plans (duration is immutable), set price and availability per branch, schedule future prices (up to 1 year, never in the past), same-day edit replaces instead of duplicating
- [x] Joining fee and day-pass fee per branch (0 = none), effective-dated
- [x] "Copy prices from another branch" (skip existing or overwrite), price history per plan per branch
- [x] Read APIs: plan x branch grid (Location Admin sees only their branch; only SuperAdmin sees archived plans) and `GET /locations/{id}/pricing` = what is sellable today + fees
- [x] Lookup service for CP7: `PricingService.requireOffer(plan, location, date)` and `feeAt(location, type, date)`
- [x] Rules: a plan needs a price before it can be offered; archived plans and inactive branches cannot be priced; max Rs 1,00,000
- [x] All changes audited
- **DoD:** 19 API tests (catalog, per-branch prices, scheduling, history, availability, fees, copy, role access, audit, sales lookup). **Verified:** 83 tests total, 0 failures on PostgreSQL 17 and your local PostgreSQL 18 (scratch DB, dropped).
- **Note:** money in the API is integer **paise** (150000 = Rs 1,500). A Jackson 3 behaviour was fixed along the way: omitting a primitive boolean in a request is an error, so optional flags are `Boolean` and required ones are `@NotNull` for a clear field message.

## CP6: Members, trials and leads ✅
- [x] `person` (migration V7): name + phone required, phone unique (E.164), optional email, gender, date of birth, address, emergency contact, photo link, source (walk-in, referral, website/WhatsApp, Instagram, partner + partner name, other), assigned trainer, WhatsApp consent, notes
- [x] One record from lead → trial → member (stage LEAD / TRIAL / MEMBER / INACTIVE); a duplicate phone is refused and names the existing person (only if the caller may see them)
- [x] Search by name or phone with filters (location, stage, trainer, source, follow-ups due) and sort; paginated (max 100 per page); indexed for ~1,000+ per location
- [x] Trials and day passes (free or paid, payment mode, default fee = the branch's day pass fee); a lead becomes a trial on the first visit
- [x] Follow-up status (new, contacted, will join, not interested, joined) and follow-up date
- [x] Transfer between locations with history; the trainer assignment is cleared unless that trainer also works at the new location
- [x] Stage changes (mark member, inactive, reactivate), notes timeline
- [x] Trainers see only their assigned people; Location Admins only their branches (anything else answers 404, so ids cannot be probed)
- [x] Removing a staff member clears their trainer assignments; a location with people or history cannot be deleted
- [x] All changes audited (PERSON_CREATED, _UPDATED, _FOLLOW_UP, _TRIAL_RECORDED, _STAGE_CHANGED, _TRANSFERRED, _NOTE_ADDED)
- **DoD:** 34 API tests (create/validation, duplicates, scoping, trainer view, search/filters/pagination, update, follow-up, trials and day-pass fees, stage rules, transfer, notes, permissions, cross-module rules, audit). **Verified:** 120 backend tests, 0 failures on PostgreSQL 17; frontend typecheck, lint, 25 unit tests and production build clean; 20 real-browser checks for this screen plus a full re-run of the earlier 42 (62 total, all passing) against a scratch backend and database.
- **Notes:** `joinedOn` is set when someone is made a member and will be replaced by the first membership start date in CP7. Active/expiring/expired status arrives with memberships (CP7/CP8). Photo upload arrived with Cloudinary (CP10).

## Owner account, staff by branch, website order
- [x] `BOOTSTRAP_OWNER_EMAIL` / `_NAME` / `_PHONE`: the gym owner is created once as a second SuperAdmin and takes the owner title. If another account held it, the public profile (photo, bio, title) moves with the title and the old account stops being listed on the website
- [x] Staff page is grouped by branch (Laxmi Nagar, Madhu Vihar, then "All branches" for the owner). Drag the handle to reorder; `PUT /api/v1/staff/website-order` saves it and the website shows people in that order per branch, with the owner always first. Needs the website permission; off while a search or filter hides people
- [x] Errors are also raised as toasts (they sit above open dialogs); no zoom on phones; no scrollbars below `lg`
- Cleaning test data: `backend/scripts/clean-members-and-payments.sql` removes all members and payments and keeps staff, plans, locations and website content

## CP7: Memberships, payments, receipts ✅
- [x] Migration V8: `membership`, `membership_extension`, `payment`, `receipt_counter`, `cash_close`, `import_batch`; the person row keeps a snapshot (`paid_until`, current plan) so lists and search stay fast
- [x] **Link a person to a plan with a start date; the end date is calculated** (start + plan months − 1 day). Renewing while active starts the day after the current end; after expiry it defaults to today; backdating up to 366 days for people who joined earlier; overlaps are refused
- [x] **Payment is recorded in the same transaction as the sale, collected-by is the signed-in staff member automatically**, with mode (cash, UPI, card, bank transfer, other) and optional reference
- [x] Joining fee on the first membership only (waivable with a reason); discount with a reason, Location Admin capped at 5% of the list price, SuperAdmin up to the list price; optional expected-total check so a price change mid-dialog cannot surprise the counter
- [x] Receipt numbers are gap-free per location per financial year (`LNX/2026-27/000123`), safe under parallel sales
- [x] Void with a reason (SuperAdmin by default): the original is stamped, a negative reversal row gets its own receipt number, the membership is cancelled and the person's status is recalculated
- [x] Extend a membership by 1–365 days with a reason; later queued memberships shift with it
- [x] Cash is just a payment mode chosen while recording the payment. There is no end-of-day cash-close screen (removed on request; migration V9 drops its table). Collections are filtered by mode (All / Cash / UPI / Card / Bank / Other) on the dashboard and the payments list
- [x] One active membership per person, enforced by a row lock, tested with parallel requests
- [x] Trainers viewing memberships never see money fields
- **Screens:** "Sell / Renew membership" dialog on the member profile (plan, start date, discount, live total and dates, payment mode, "Collected by <you>"), membership and payments cards, Payments list (date range, location, mode, collector, type, origin, search, totals by mode), printable Receipt page (WhatsApp share, void).
- **DoD:** 23 sales API tests (dates, renewal, backdating, joining fee, discount cap, parallel receipt numbering, double-sell race, void, extend, cash totals, standing filters, audit) + date unit tests.
- **Notes:** Day-pass fees recorded before CP7 are not back-filled into payments. There is no database exclusion constraint for overlapping memberships; the row lock plus the service check prevent them.

## CP8: Dashboard and expiry lists ✅
- [x] `GET /api/v1/dashboard`: active members, expiring in N days (default 7), recently expired (30 days), members without a plan, new this month, leads, trials, follow-ups due; per location and in total; collections (today, this month, by mode) only for people with PAYMENT_VIEW, optionally narrowed to one payment mode (`?mode=CASH`)
- [x] Members list filters: Active / Expiring in 7 days / Expired in last 30 days / Expired (all) / No plan yet, plus plan and expiry-date range, sort by expiry (soonest or latest first). This replaces WhatsApp reminders for now
- **Screens:** Dashboard with stat cards linking to the filtered lists, a cash / UPI / all filter on collections, "Expiring soon" and "Recently expired" lists with a Renew button, collections, by-location table
- **DoD:** 4 dashboard API tests; performance test with 5,000 generated people: list, search, expiry sort and dashboard each answer in 3–10 ms (limit asserted at 1.5 s).

## CP9: Bulk entry of existing members ✅
- [x] One grid for fast entry: **Name (max 50), Phone (exactly 10 digits), Plan (dropdown of what the branch sells), Start date (date picker), Collected by (dropdown of the owner and that branch's admins), Payment mode**. The server works out the **expiry date** and shows it after "Check rows". No amount column: the plan price at the start date is stored and marked not counted in revenue. Everything else about the member is filled in later from the profile
- [x] Phone numbers stay unique: every spelling (+91, 0 prefix, spaces) is the same number; the check happens in the form, in the API, in the import sheet and in the database (unique index). Parallel requests for one number create exactly one person (tested)
- [x] Mobile first: on phones every member in the grid is a card of large labelled fields (16px text, 44px controls), lists (members, staff, payments, dashboard locations, import history) become card lists instead of sideways-scrolling tables, filters sit in a two-column grid, and name and phone each take a full row with the other fields paired two per row, and the Check / Import buttons stay pinned to the bottom of the screen
- [x] Type in the grid, paste straight from Excel (with or without a header row; phones with +91 or spaces are cleaned, "gpay" becomes UPI, usernames become names), or upload a CSV. Every member is entered independently (choosing a plan or date for one never changes another row); only collector (you) and payment mode (Cash) start pre-filled
- [x] Plan can be its name or its length ("3 months", "3m", "quarterly", "1 year"); dates accept 01/12/2026, 1-12-2026, 2026-12-01, 1 Dec 2026 (impossible dates such as 31/02 are rejected); "gpay", "phonepe", "neft" and similar map to UPI / bank transfer
- [x] Collected-by is matched to an active staff member by name or username (unknown or ambiguous names are reported per row)
- [x] "Check rows" (dry run) writes nothing and reports every row; import is all-or-nothing, or "skip rows with problems"; up to 500 rows per import
- [x] Imported people become members with a legacy membership and legacy payment (no receipt number, no joining fee, WhatsApp consent off). If no amount is typed the plan price at the start date is stored but marked **not counted in revenue**
- [x] Undo a whole import (by batch); refused if any imported person has had later activity (renewal, edit, note, trial, transfer, void, extension)
- [x] Delete a member (permission MEMBER_DELETE, on by default for Location Admin and SuperAdmin; trash icon in the list and a Delete button on the profile): removes the person, notes, visits, transfers, memberships and imported payments for good and frees the phone number. Refused, with a clear message, once the person has any payment with a receipt (those are the books: mark them inactive instead). A snapshot stays in the audit trail
- [x] Delete a staff member from the Staff list (trash icon) or their profile: signs them out at once, keeps the payments they collected and the audit trail, frees their phone and email
- [x] Imported members are editable and renewable like any other; renewal charges no joining fee
- [x] Location Admins were given the IMPORT_RUN permission (SuperAdmin has everything; trainers cannot import)
- **DoD:** 10 import API tests, plan-matcher and amount-parsing unit tests, 23 frontend unit tests for paste/CSV parsing, date parsing and expiry calculation.

**Verified for CP7–CP9:** 171 backend tests, 0 failures (PostgreSQL 17); frontend typecheck, lint, 55 unit tests and production build clean; 8 more real-browser checks for deleting members and staff (list, profile, phone, receipt refusal, imported member); real-browser run against a scratch backend and database: 15 checks for selling, renewing, discounts, backdating, receipts, payments filters, extend, void, the dashboard cash/UPI filter and printing; 12 checks for the import grid (pickers, 10-digit phone, 50-char name, Excel paste, CSV, dry run, duplicates, undo, phone-sized screen); every page screenshotted at 390 px wide with no horizontal overflow; the earlier 62 checks re-run and passing.

- **Gym phone number:** migration V10 moves the seeded branches (Laxmi Nagar, Madhu Vihar) from the old number to **+91 88001 48700**, for both phone and WhatsApp. Receipts and location pages read it from the location record, so it changes everywhere at once. Change it later by editing the location. The public website (neelkanthgym.in) is a separate project and still needs the same update.

## CP10: Media (Cloudinary), photos and gallery ✅
- [x] Signed direct-to-Cloudinary uploads: the browser asks `POST /api/v1/media/upload-ticket` and sends the file straight to Cloudinary; the API secret never leaves the server. Types limited to JPG/PNG/WebP, 10 MB, folders `neelkanthgym/staff` and `neelkanthgym/gallery`
- [x] The server proves an upload happened by checking Cloudinary's response signature (no Admin API call) and that the file sits in the right folder. Forged, tampered or wrong-folder receipts are refused
- [x] Images are delivered through the Cloudinary CDN with automatic format and quality (`f_auto,q_auto`) in fixed sizes (avatar, portrait, thumb, medium, full); replaced and deleted images are removed from Cloudinary (best effort; a failed delete never blocks the user, and only files this app created can be deleted)
- [x] Staff/owner photos: upload, replace and remove for yourself (My profile) or for others (SuperAdmin, or a website manager at a shared branch). A pasted link still works. Saving the profile form never wipes an uploaded photo
- [x] Gallery page has a second tab, **Team photos**: every owner/staff member as a card with add, replace and remove photo, plus "Website details" (show, title, position). Branch admins manage their own branch's people; the owner's photo is managed by the owner. The public team API flags the owner (`owner: true`) so the site can show the owner portrait separately from the trainers
- [x] "Our team" on the website: `Show in team`, title and order per person (`PUT /staff/{id}/website`); the SuperAdmin (owner) shows for every branch
- [x] Gallery (`/gallery`): multi-photo upload with drag and drop, captions, alt text, hide/show, reorder, delete; per branch or for every branch (every-branch photos are SuperAdmin only); every change audited
- [x] Public read-only API (no staff sign-in but needs the website key in `X-Website-Key` = `WEBSITE_API_KEY`; GET only, `Cache-Control: public, max-age=60`): `/api/v1/public/gallery`, `/team`, `/notices`, each with optional `?location=LNX`. No ids, phones, emails or member data; CORS only for `PUBLIC_CORS_ORIGINS`, without credentials
- [x] A branch that has website photos or notices cannot be deleted until they are removed
- [x] Without `CLOUDINARY_URL` everything else works; photo/gallery uploads answer a clear "image storage is not set up yet" (503, code `MEDIA_NOT_CONFIGURED`)
- **Settings** (`backend/.env`): `CLOUDINARY_URL=cloudinary://API_KEY:API_SECRET@CLOUD_NAME` and `PUBLIC_CORS_ORIGINS=https://neelkanthgym.in,https://www.neelkanthgym.in` (comma separated). New migration: V11.
- **DoD:** 33 backend tests (signature, folder and tamper checks; ticket permissions; photo replace/remove with Cloudinary delete; gallery CRUD, scoping, reorder; public output and CORS), 3 frontend unit tests, 32 real-browser checks including a 390 px phone pass.

## CP11: Notices ✅
- [x] Admin/SuperAdmin post announcements (`/notices`): title, message, type (announcement, closure, holiday, offer), branch or every branch, first and last day (last day optional), draft or publish now
- [x] Lifecycle: Draft, Scheduled, Live, Ended (computed from dates in India time); publish, take down, edit, delete; every step audited (NOTICE_CREATED/UPDATED/PUBLISHED/UNPUBLISHED/DELETED)
- [x] Location Admins manage their own branches only; every-branch notices are SuperAdmin only (needs `NOTICE_MANAGE`)
- [x] Live notices appear on the website through `GET /api/v1/public/notices?location=LNX` (own branch plus every-branch notices)
- Not included yet: WhatsApp broadcast of notices to members (WhatsApp is out of scope for now).
- **DoD:** 9 backend tests (lifecycle, date window, scoping, validation, audit, public visibility).

## Website integration ✅
- [x] The public website (repo `neelkanthgym`) shows the owner, each branch's coaches, a mixed-layout gallery per branch and live notices, read **on its server** from `/api/v1/public/*`. The endpoints need the shared key in header `X-Website-Key` (= `WEBSITE_API_KEY` on the CRM, `CRM_WEBSITE_KEY` on the website); with no key set they answer 401. The website's origin stays in `PUBLIC_CORS_ORIGINS`. If the CRM is unreachable the website falls back to its built-in team and hides gallery and notices
- [x] **Owner** is its own flag (V13, one person only, a SuperAdmin sets it; naming a new one moves the title), independent of the SuperAdmin role. The owner appears on every branch
- [x] **Team members** (Gallery → Team photos): add (name, title, branch; no phone and no sign-in), edit name/title/position/visibility/owner, add/replace/remove photo, delete. Staff phone is now optional (V12) and a blank username is generated from the name
- Settings: `WEBSITE_API_KEY` (server `crm.env`, kept by `make-env.sh`). Tests: 209 backend, 58 frontend, browser suites for team/staff/website

## Deployment (started during CP12) ✅ backend live
- [x] Backend runs on Oracle Cloud Always Free (Chicago): 1 OCPU / 6 GB ARM, Ubuntu 24.04, Java 25, PostgreSQL 17 on the same server, Caddy for HTTPS at **https://api.neelkanthgym.in** (see `deploy/oracle/README.md`)
- [x] One-command deploy with automatic rollback if the new version is unhealthy; Always Free allowance is checked before anything is created
- [x] Nightly database backup (02:30 IST) kept on the server and copied to a private Oracle bucket
- [ ] Admin console on Vercel at an `neelkanthgym.in` subdomain (needs `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_GOOGLE_CLIENT_ID`, and the Google OAuth origin)
- [ ] Still in CP12: rate limiting, CI, load test

## CP12: Hardening and delivery ⬜
- [ ] Rate limiting on auth and public endpoints
- [ ] Dockerfile, GitHub Actions CI, deployment and DB migration guide
- [ ] Load test of key queries; connection pool tuning; backup/restore notes
- [ ] Security review pass


## Frontend (staff console) — `frontend/`

Built after backend CP5 so everything built so far can be tested live. Next.js 16 + Tailwind 4, same theme/logos as neelkanthgym.in, dark and light.

| Screen | Status |
| --- | --- |
| Google sign-in, session restore, auth guard | ✅ |
| App shell (sidebar on desktop, bottom tab bar on phones, theme toggle, user menu) | ✅ |
| Navigation grouped into five sections with page tabs: People (Members, Staff, Import members), Billing (Payments, Plans & pricing), Website (Gym photos, Team photos, Notices), Dashboard, Locations | ✅ |
| Dashboard (stats, setup checklist) | ✅ |
| Locations (list, add, edit, activate/deactivate) | ✅ |
| Staff (search, filters, create, profile, access, permission exceptions, remove) | ✅ |
| Plans & pricing (price grid, scheduled prices, history, fees, copy prices, archive) | ✅ |
| My profile | ✅ |
| Members (search, filters, pagination, add person, profile, edit, trials and day passes, follow-ups, transfer, stage changes, notes) | ✅ |
| Sell / renew membership, payments, receipts (print, WhatsApp, void) | ✅ |
| Dashboard with expiring / recently expired lists and collections | ✅ |
| Bulk import grid (type, paste from Excel, CSV, check, import, undo) | ✅ |
| Gallery, notices, staff photos and website details | ✅ |

Checks: typecheck, lint, production build and 13 unit tests pass; pages screenshotted in dark and light (desktop and mobile) against a mock API.
**Not yet verified:** real Google sign-in and the live backend (next step: test live).

### Frontend update: forms and verification

- Every phone box (locations: phone and WhatsApp; staff: create and edit) has a country-code picker, India (+91) by default; values are stored as E.164. Locations have Country, State and City dropdowns (India by default; falls back to typing where no list exists). Backend V6 adds `location.country`.
- Dropdowns and filters share one style (chevron inside the box); input focus shows a border change only (no ring).
- Create/edit dialogs mount their form only while open, so each opening starts clean.
- Verified end to end in a real browser against a real backend and scratch database (not the dev data): locations (create, edit, validation, duplicate code, deactivate, activate), staff (create, duplicate phone, search, filters, edit profile, edit access and overrides, deactivate, reactivate, self-protection, delete), plans and pricing (create, duplicate, price, scheduled price, history, past date refused, off and on, rename, fees, copy, archive, restore). 35 checks, all passing. Backend: all tests pass.
