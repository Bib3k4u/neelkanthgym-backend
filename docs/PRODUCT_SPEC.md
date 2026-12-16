# Neelkanth Gym CRM: Product & Functional Specification

| | |
|---|---|
| **Status** | Draft v0.2 (decisions from the tech-stack round folded in) |
| **Date** | 2026-12-15 |
| **Public site** | https://neelkanthgym.in (repo: `Bib3k4u/neelkanthgym`, Next.js) |
| **CRM (planned)** | `admin.neelkanthgym.in` (UI), `api.neelkanthgym.in` (backend API) |
| **This repo** | `neelkanthgym-backend` |

---

## 1. Purpose and scope

A **staff-only** CRM for Neelkanth Gym (currently **two branches**: Laxmi Nagar and Madhu Vihar, both in Delhi). It replaces registers and spreadsheets for:

1. Keeping member, trial and lead records.
2. Selling and renewing membership plans and recording the payment taken at the counter.
3. Showing owners and branch admins who is active, who is expiring and how much was collected.
4. Managing the content of the public website (schedules, trainers, photos, hours, notices) without a developer.
5. Telling members about notices and expiries, with WhatsApp as the primary channel.

### 1.1 Out of scope for v1
- Member login, member app or any member-facing screen (a later phase; the site's "Member app" section is a concept only).
- Online payments or payment gateway.
- Partial payments, instalments and dues (payment is always made in full at the counter).
- Coupon codes (planned later; see 8.3 for how v1 stays compatible).
- Cross-location access for members.
- Biometric or QR attendance, class booking, trainer payroll and commissions, expenses, merchandise or POS, body-progress tracking.

### 1.2 Decisions already made

| # | Decision |
|---|---|
| D1 | Only staff log in. SuperAdmin creates staff accounts. No member accounts. |
| D2 | Prices are **GST-inclusive**. The price set by SuperAdmin is exactly what the member pays; nothing is added. v1 issues **receipts**, not tax invoices. |
| D3 | Payment is taken **in full, at the counter**, and recorded in the CRM. No dues or instalments. |
| D4 | Plans are the **same for all members** (not tied to Morning, Ladies or Evening batches). SuperAdmin may set a different price for a plan at a particular location (see 5.4). |
| D5 | A member belongs to **one location**. They cannot train at another branch. To move, they contact an admin, who **transfers** the member. |
| D6 | Member profile: **name and phone are mandatory**; everything else (email, DOB, gender, address, emergency contact, notes) is optional. |
| D7 | Existing members will be **imported** (name, phone, plan, expiry, who collected the payment). |
| D8 | **WhatsApp is the primary notice channel.** A second channel (SMS or email) will be decided later. WhatsApp API costs money, so the cost-free route is supported first (see 7.4). |
| D9 | Coupon codes will come **later**. |
| D10 | **Phone numbers are unique.** One phone = one member (and one staff member). No shared numbers. |
| D11 | Plan **types** are the same at each branch (Monthly, 3M, 6M, 12M, ...) but a branch may have its own **price**, and a plan is offered only where a price exists for that branch. |
| D12 | Staff **sign in with Google** (no passwords). SuperAdmin creates staff with username, phone and optional email; login needs an email, because the email is the Google account. |
| D13 | **Trainers can log in**. For now they only see the members assigned to them. |
| D14 | A **Location Admin can give up to 5% discount**; anything above that needs a SuperAdmin. |
| D15 | **No WhatsApp sending yet.** Expiring and expired members are shown on the SuperAdmin and Location Admin dashboards; staff contact them manually. Automation comes later. |
| D16 | Images (gym, trainers) are stored in **Cloudinary**. |

### 1.3 Assumptions (please confirm)
- **A1. (resolved, see D11)** Plans are not tied to batches. Price and availability are per branch.
- **A2. (resolved, see D13)** Trainers are **staff records** and can log in. A staff record may also exist with login disabled (needed to attribute imported payments).
- **A3.** Receipts are numbered per location, per financial year (April to March).
- **A4.** Staff without an email cannot have login enabled (Google needs an email). Email stays optional for staff who never log in.

---

## 2. Roles and permissions

### 2.1 Roles

| Role | Description | Login |
|---|---|---|
| **SuperAdmin** | Owner level. All locations, all data, staff management, pricing, website, settings. | Yes |
| **Location Admin** | Runs one or more assigned locations. May also be a trainer (a person can hold both roles). | Yes |
| **Trainer** | Staff member shown on the website and optionally assigned to members. Limited CRM access if given a login. | Optional (A2) |

A staff member is one *person* record with **zero or more roles** and **one or more assigned locations**. Permissions are the union of their roles, limited to their locations.

### 2.2 Permission matrix
(✔ = allowed, ◐ = limited, ✘ = no)

| Capability | SuperAdmin | Location Admin | Trainer (with login) |
|---|:--:|:--:|:--:|
| View dashboard | ✔ all locations | ✔ own location(s) | ◐ simple view |
| View / search members | ✔ | ✔ own location | ◐ own location, no payment data |
| Add / edit members | ✔ | ✔ own location | ✘ |
| Transfer member to another location | ✔ | ✔ (from or to own location) | ✘ |
| Add trial / lead, convert to member | ✔ | ✔ | ◐ add only |
| Sell / renew membership, record payment | ✔ | ✔ | ✘ |
| Extend membership | ✔ | ✔ | ✘ |
| Void a payment (reversal) | ✔ | ✘ unless granted | ✘ |
| Apply discount on a sale | ✔ | ◐ up to a limit set by SuperAdmin | ✘ |
| View payments and reports | ✔ all | ✔ own location | ✘ |
| Export data (CSV) | ✔ | ◐ own location, if granted | ✘ |
| Manage plans and prices | ✔ | ✘ (view only) | ✘ |
| Manage staff and roles | ✔ | ✘ | ✘ |
| Manage locations and settings | ✔ | ✘ | ✘ |
| Edit website content for a location | ✔ | ✔ own location | ✘ |
| Publish notices | ✔ | ✔ own location | ✘ |
| Import members | ✔ | ✘ | ✘ |
| View audit log | ✔ | ◐ own location, limited | ✘ |

Permissions are stored as **actions** (for example `payment.void`, `member.export`), not hard-coded to role names, so SuperAdmin can adjust them per person later without a code change. The table is the default set.

---

## 3. Modules at a glance

| Module | Purpose | Phase |
|---|---|---|
| Auth and staff | Google sign-in, create staff, roles, locations | MVP |
| Locations | Branch details and settings | MVP |
| Members | Profile, status, history | MVP |
| Trials and leads | Walk-ins, trials, follow-ups, conversion | MVP |
| Plans and pricing | Plans, per-location prices, joining fee | MVP |
| Memberships | Sell, renew, extend, transfer | MVP |
| Payments and receipts | Counter payments, receipts, void | MVP |
| Dashboards and reports | Owner and branch views | MVP |
| Website manager | Content, photos, notices for the public site | MVP |
| Notices and reminders | Website notices; expiring/expired members on the dashboard | MVP (no sending) |
| Data import | Load existing members | MVP (one-off) |
| Audit log | Who changed what | MVP |
| Attendance (manual check-in) | Visit history | Phase 2 |
| Coupons | Coupon codes | Phase 2 |
| Automated WhatsApp / SMS | Provider integration | Phase 2 |
| Member app | Member-facing | Phase 3 |

---

## 4. Locations

**Fields:** name, short code (e.g. `LNX`, `MDV`, used in receipt numbers), address, phone, WhatsApp number, email, Google Maps link and embed id, opening days and hours (with sessions), status (active/inactive).

**Rules**
- A location exists even if there is only one; every member, payment, staff assignment and notice is tied to one.
- Deactivating a location hides it from new entries; history stays.
- The two existing branches are seeded from the public site's `src/lib/gym.ts`.

---

## 5. Plans and pricing

### 5.1 Plan
- **Name** (for example "Monthly", "Quarterly"), **duration** (1, 3, 6, 12 months or custom), **status** (active/archived), **description** (optional).
- Plans are configured by SuperAdmin, never hard-coded.
- Archiving a plan stops new sales but keeps all history.

### 5.2 Price
- A plan is offered at a location **only when that location has a price for it** (D11). There is no hidden default: SuperAdmin sets each branch's price explicitly (a "copy prices from another branch" helper makes this quick).
- Prices are GST-inclusive, in INR.
- **Optional one-time joining fee** (may differ per location; can be zero). Charged only on a member's *first* membership, unless an admin waives it.
- Prices are stored as whole paise (integers) to avoid rounding errors.
- **Price history:** changing a price creates a new effective version. Past memberships keep the price they were sold at.

### 5.3 Other sellable items
- **Day pass / trial fee:** configurable amount (can be 0) per location.
- Optional later: class packs, personal training packages.

### 5.4 Display
Admins see the price of each plan offered at the member's location when selling. SuperAdmin sees a plan-by-location price grid and can edit it in one place.

### 5.5 Coupons (later)
Not built in v1. The sale and payment records already store `list_price`, `discount_amount`, `discount_reason` and (nullable) `coupon_id`, so coupons can be added without changing existing data.

---

## 6. Members, trials and leads

### 6.1 One person record
A **person** record is kept for every lead, trial visitor or member, so that nobody is entered twice. Its status changes over time.

**Fields**

| Field | Required | Notes |
|---|:--:|---|
| Full name | ✔ | |
| Phone | ✔ | Stored in international format (default +91). |
| Email | | Optional |
| Gender | | Optional |
| Date of birth | | Optional |
| Address | | Optional |
| Emergency contact (name and phone) | | Optional |
| Photo | | Optional |
| Location | ✔ | Branch the person belongs to |
| Source | | Walk-in, referral, website/WhatsApp, Instagram, partner (for example Cult.fit), other. If partner, partner name as free text |
| Assigned trainer | | Optional staff link |
| WhatsApp consent | | Whether the person agreed to receive WhatsApp messages |
| Notes | | Free text |
| Joined on | ✔ | Date of first membership, or the legacy value on import |
| Created by / at | auto | |

### 6.2 Status
`lead` → `trial` → `active` ⇄ `expired` → `inactive`

- **Active / expiring / expired are calculated from the latest membership end date**, not typed in by staff. "Expiring soon" is a window (default 7 days, configurable).
- A person with no membership is `lead` or `trial`.
- `inactive` is set manually (or after a configurable period expired, for example 12 months) to keep lists clean.

### 6.3 Duplicate handling
- **Phone is unique (D10)** and enforced by the database. On creation the app searches first; if the phone exists it shows the existing person and the admin opens them instead.
- Phones are stored in one normalised format, so "98106 42646", "09810642646" and "+91 98106-42646" are the same number.

### 6.4 Trials and day visitors
- Record: name, phone, visit date, trial type (free trial or paid day pass), fee collected (if any, with payment mode), follow-up status, notes.
- Follow-up status: `new`, `contacted`, `will join`, `not interested`, `joined`.
- **Convert to member** takes the same person record and starts a membership. No re-entry of details.
- A trial with a fee is recorded as a payment of type `trial`.

### 6.5 Leads from the website
Enquiries that today go straight to WhatsApp can also be logged as leads (manually in v1; automatic capture from a website form is Phase 2). Each lead has an optional follow-up date, and the dashboard shows follow-ups due today.

### 6.6 Member list and profile
- **List:** search by name or phone, filter by location, status, plan, expiry range, trainer, source. Sort by expiry date. Export (permission-controlled).
- **Profile page:** details, current membership with days left, membership history, payment history, notes, change history.
- **Actions from the profile:** renew, extend, record trial or payment, transfer, edit, add note, send WhatsApp (see 7.4).

---

## 7. Memberships, payments, notices

### 7.1 Membership record
Person, location, plan, **start date**, **end date**, list price, discount amount, discount reason, joining fee, **final amount paid**, status, created by, created at, notes, and a `legacy` flag for imported rows.

### 7.2 Business rules
1. **End date** = start date + plan duration, minus one day (a 1-month plan starting 1 Jan ends 31 Jan).
2. **Renewal while still active:** the new membership starts the day **after** the current one ends (the member does not lose days).
3. **Renewal after expiry:** starts on a date chosen by the admin, defaulting to today.
4. **Backdated start dates** are allowed for admins (for people who joined earlier and are being entered late).
5. **Joining fee** is added only for a person's first membership unless waived (with reason).
6. **Discount** is a manual amount with a mandatory reason. A Location Admin may discount **up to 5%** of the list price (D14, configurable in Settings); above that, a SuperAdmin must do the sale.
7. **Extension:** an admin can add days to a membership (for example closure days, compensation) with a reason. It changes the end date and is logged. Full pause and freeze is a later phase.
8. **Transfer to another location (D5):** an admin moves the person to another branch. The person keeps their entire history, the current membership continues until its end date, and the transfer is logged with who did it and why. New sales use the new location's prices.
9. Only **one active membership** per person at a time (renewals queue after it). Cancelling is done by an admin with a reason, as an end-date change or a void of the sale.

### 7.3 Payments
Payment is made in **full, at the counter**, and the admin records it right away.

**Fields:** amount, date and time, **mode** (Cash, UPI, Card, Bank transfer, Other), **reference** (UPI transaction id or similar, optional), **type** (membership, joining fee, trial, other), person, membership (if any), location, **collected by** (the logged-in staff member, set automatically), receipt number, notes.

**Rules**
- A membership sale and its payment are created **together in one step**; you cannot sell without recording how it was paid.
- **Payments are never edited or deleted.** A mistake is corrected by **voiding** it (SuperAdmin, or an admin if granted). A void creates a reversal entry with a mandatory reason, and the original is marked voided; then a new correct payment is entered if needed.
- **Refunds** use the same mechanism: a reversal entry with reason. No automatic money movement; the money is handled in person.
- **Receipt number:** sequential, no gaps, per location and financial year, for example `LNX/2026-27/000123`. Voided numbers are not reused.
- **Receipt output:** printable or PDF page, and a WhatsApp-shareable link. It shows the gym name and address, member, plan, dates, amount, mode and collector. It states the amount is inclusive of applicable taxes. **No GST breakdown in v1** (D2); a GST invoice would be an add-on if you register the details later.
- **Cash close (end of day):** per location per day, the system shows expected cash (sum of cash payments) and the admin enters the counted cash. The difference and a note are saved. UPI and card are listed separately for reconciliation.

### 7.4 Notices and reminders (WhatsApp first, automation later)

> **Current decision (D15):** no messages are sent by the system yet. Expiring and expired members appear on the SuperAdmin and Location Admin dashboards (see 8.1, 8.2). The table below describes the later phases.

Because WhatsApp API messaging has a cost (D8), v1 supports two levels:

| Level | What happens | Cost | Phase |
|---|---|---|---|
| **A. Click-to-chat (manual)** | The CRM builds a message and opens `wa.me/<phone>?text=...` for each member, so staff send it from the gym's own WhatsApp. Works for expiry reminders and individual messages. A bulk notice produces a recipient list with a "send" button per row. | Free | **MVP** |
| **B. Automated sending** | A WhatsApp Business API provider sends template messages in bulk, with delivery status. SMS or email can be added as a second channel. | Per message | Phase 2 (provider decided later) |

**Design rules (both levels)**
- Messages are **explicit staff actions**: nothing is sent just because a contact exists.
- Each person has a **WhatsApp consent** flag. Notices go only to people with consent; imported members are treated as "unknown", and are used for membership-related messages only until confirmed. (See open question Q5.)
- **Audience** is chosen per notice: a location, or all locations; active members only, or also expiring or expired.
- A notice has: title, message, location(s), optional start/end for the website banner, whether to also notify members, and who created it.
- The notification log records for each person: notice, channel, who triggered it, when, and (in B) delivery status.
- Message **templates** (for example expiry reminder, closure, holiday) are stored and editable by SuperAdmin.

**Expiry reminders:** a list of members expiring in the next N days (default 7), already expired in the last N days, with one-click WhatsApp for each.

---

## 8. Dashboards and reports

### 8.1 SuperAdmin dashboard (all locations, filterable)
- Active members, with a per-location comparison.
- New joins, renewals and expiries this period.
- **Collections** by day/week/month, by location, by payment mode and by staff member.
- Trials and leads, with conversion rate.
- Expiring in 7 days and expired in the last 30 days, with links to the list.
- Voids and discounts given (to spot misuse).
- Recent activity (payments, plan changes, website changes).

### 8.2 Location dashboard (Location Admin)
- Today's collection by mode.
- Members expiring this week, with one-click reminder.
- Trial visitors and follow-ups due today.
- New joins this month.
- Active notices on the public site.
- Cash close status for today.

### 8.3 Trainer view (only if a trainer has a login)
- Their assigned members and expiries. No payment or revenue data.

### 8.4 Reports (all exportable to CSV by permission)
- Collections by date range, location, mode, staff.
- Memberships sold, renewals, and retention.
- Expiry list.
- Member list with filters.
- Discount and void report.
- Trial-to-member conversion.
- Cash close history.

Every number on a dashboard links to the underlying records.

---

## 9. Website manager

The public site is currently static: the content is hard-coded in `src/lib/gym.ts`. The CRM becomes the source of truth, and the site reads from the API.

### 9.1 What can be managed

| Content | Notes |
|---|---|
| **Branch details** | Address, phone, WhatsApp, email, map link and embed, per branch |
| **Opening hours and sessions** | Per branch (currently the same for both) |
| **Class schedule** | Per branch: period (morning, ladies, evening), title, days, time, coach, activities, note |
| **Trainers** | Name, role, photo, branch, shown on website (yes/no). Linked to the staff record |
| **Photos** | Hero, gallery, trainer photos. Upload, replace, reorder, alt text. Converted to WebP automatically |
| **Programs** | Name, category, description, tag |
| **FAQs and owner section** | Text content |
| **Notices** | Closure or holiday banners, with start and end |

### 9.2 Publishing
- Every content item has **draft** and **published** states, with a **preview** of how it looks on the site before publishing.
- Changes can be **scheduled** (start/end time), mainly for notices.
- A **history** records who published or removed each change.
- Location Admins can edit only their own location's content. SuperAdmin can edit everything.

### 9.3 Closure and holiday notice (key workflow)
1. Admin picks the location (or all), writes the message and sets start and end.
2. Optionally ticks "notify members" (WhatsApp, see 7.4).
3. Preview, then publish. The public site shows a banner within seconds.
4. At the end time the banner disappears automatically. Admin can also remove it earlier.

### 9.4 How the site consumes it
- The CRM backend exposes **read-only public endpoints** (no login) for site content and active notices.
- The Next.js site fetches with caching and is told to **refresh immediately when something is published**, so a closure notice appears quickly without rebuilding the site.
- **Fallback:** if the API is unavailable, the site shows the last good content (and the current hard-coded data as a final fallback), so the public site never breaks because of the CRM.
- Public endpoints return **only website content**, never member data.

---

## 10. Data import (existing members)

You have: name, phone, plan, expiry date, and who collected the payment. This is a one-off, controlled import.

### 10.1 Input
CSV or Excel with columns:

| Column | Required | Notes |
|---|:--:|---|
| `name` | ✔ | |
| `phone` | ✔ | Cleaned to +91 format (strips spaces, dashes and leading 0) |
| `location` | ✔ | Laxmi Nagar or Madhu Vihar. Needed because every member belongs to a branch |
| `plan` | ✔ | Matched to an existing plan name (a mapping screen handles variants like "3 month", "quarterly") |
| `expiry_date` | ✔ | |
| `start_date` | | If missing, calculated as expiry date minus the plan duration |
| `amount` | | If missing, stored as unknown (see below) |
| `payment_mode` | | If missing, stored as unknown |
| `collected_by` | | Matched to a staff member by name |
| `email`, `notes` | | Optional |

### 10.2 Process
1. SuperAdmin creates the **staff records first** (including trainers without logins) and the **plans**, so these can be matched.
2. Upload the file. The system runs a **dry run**: row-by-row validation, with a report of errors, duplicates (same phone), unmatched plans and unmatched staff.
3. Admin fixes the file or the mapping and re-runs until clean.
4. **Commit.** Each import gets a batch id, so a bad import can be **rolled back as a whole**.
5. Imported memberships carry the `legacy` flag. Where no amount was given, the payment is stored as "unknown amount" and is **excluded from revenue reports**, so history does not distort the figures.

### 10.3 Rules
- Phone already in the system is reported and skipped (or merged when explicitly chosen).
- Imported members get WhatsApp consent = **unknown** (Q5).
- Members whose expiry date is already in the past are imported as expired.

---

## 11. Audit and history

- Every create, edit, void, transfer, price change, role change, import and publish action stores **who, when, what changed (before and after)** and the location.
- Audit entries cannot be edited or deleted.
- Deletion of people, payments and memberships is **soft** (hidden, not erased). SuperAdmin can restore. Payments and receipts are never deleted at all.
- A member's profile shows their own change history.

---

## 12. Data model (logical)

```
Location        id, name, code, address, phone, whatsapp, email, map_link, map_embed, hours, active
Staff           id, name, phone, email, photo, bio_public, show_on_website, active
StaffRole       staff_id, role (superadmin|location_admin|trainer)
StaffLocation   staff_id, location_id
User            id, staff_id, login (email or phone), password_hash, mfa, last_login, active
Permission      staff_id, action, granted      (overrides on top of role defaults)

Person          id, name, phone, email, gender, dob, address, emergency_name, emergency_phone,
                photo, location_id, source, source_detail, trainer_id, whatsapp_consent,
                notes, joined_on, status_override, created_by, created_at, deleted_at
Lead/Trial      id, person_id, kind(lead|trial|daypass), visit_date, fee_paymentId,
                follow_up_status, follow_up_on, notes

Plan            id, name, duration_months, description, active
PlanPrice       id, plan_id, location_id (null = default), amount_paise, effective_from
JoiningFee      id, location_id (null = default), amount_paise, effective_from
Membership      id, person_id, location_id, plan_id, start_date, end_date, list_price_paise,
                discount_paise, discount_reason, coupon_id (null), joining_fee_paise,
                final_paise, status, legacy, import_batch_id, created_by, created_at
Extension       id, membership_id, days, reason, by, at
Transfer        id, person_id, from_location, to_location, reason, by, at

Payment         id, person_id, membership_id (null), location_id, type, amount_paise, mode,
                reference, collected_by_staff_id, paid_at, receipt_no, voided_by,
                void_reason, reverses_payment_id, amount_known, import_batch_id
CashClose       id, location_id, date, expected_cash, counted_cash, difference, note, by

Notice          id, location_id (null = all), title, body, starts_at, ends_at, published,
                notify_members, created_by, published_by
MessageTemplate id, key, body
NotificationLog id, notice_id, person_id, channel, triggered_by, sent_at, status

SiteContent     branches, hours, schedule slots, programs, faqs, gallery, trainer profiles
                (each with draft/published state, version, updated_by)
MediaAsset      id, url, alt, kind, location_id, uploaded_by

ImportBatch     id, file, rows_total, rows_ok, rows_failed, created_by, rolled_back_at
AuditLog        id, actor_id, action, entity, entity_id, location_id, before, after, at
Setting         key, value  (expiring-soon days, discount limit, FY start month, etc.)
```

Conventions: ids are UUIDs, times stored in UTC and shown in IST, money in integer paise (INR), phone in E.164.

---

## 13. Key workflows

**W1. New walk-in joins**
Search phone → not found → create person (name, phone, optional rest) → choose plan (location price shown) → dates default to today → joining fee auto-added if first membership → optional discount with reason → choose payment mode → save → receipt shown → send via WhatsApp or print.

**W2. Renewal**
Open member (or from the expiring list) → Renew → system proposes the start date (day after current end, or today if expired) → confirm price → payment mode → save → receipt.

**W3. Trial visit**
Add person as trial → record fee if any → follow-up date → later "Convert to member" → W1 from the plan step.

**W4. Transfer to another branch**
Admin opens the member → Transfer → picks the new location, enters a reason → the member now appears under the new branch, with history intact.

**W5. Fix a wrong payment**
SuperAdmin opens the payment → Void with a reason → the reversal entry is created → record the correct payment.

**W6. Closure notice**
See 9.3.

**W7. Expiry follow-up**
Dashboard "expiring this week" → one-click WhatsApp (pre-filled message) → member renews → W2.

**W8. Day-end**
Admin opens Cash close → sees expected cash → enters counted cash → saves.

**W9. New staff**
SuperAdmin → Staff → add person, roles, locations, (optionally) create login → the person logs in. Trainer records without a login can still be assigned to members and shown on the website.

---

## 14. Screens (staff web app)

| Area | Screens | Who |
|---|---|---|
| Login | Login, change password, optional 2FA | All |
| Dashboard | SuperAdmin or Location dashboard | SA, LA |
| Members | List, add, profile, edit, transfer | SA, LA |
| Trials and leads | List, add, convert, follow-ups | SA, LA |
| Sell / renew | Plan, dates, discount, payment, receipt | SA, LA |
| Payments | List, receipt view, void | SA, LA |
| Cash close | Daily close | SA, LA |
| Expiry | Expiring and expired lists with WhatsApp | SA, LA |
| Reports | Collections, retention, discounts, exports | SA, LA (scoped) |
| Plans and prices | Plan list and price grid | SA |
| Staff | List, add, roles, locations, login | SA |
| Website | Content editors, media, preview, notices | SA, LA (scoped) |
| Notices | Create, schedule, notify, history | SA, LA |
| Import | Upload, dry-run report, commit, rollback | SA |
| Audit log | Search and filter | SA, LA (limited) |
| Settings | Locations, message templates, thresholds | SA |

The staff UI must work well **on a phone**, since counter staff will often use one.

---

## 15. Non-functional requirements

**Security and privacy**
- Staff authenticate with password (hashed) plus **optional 2FA, mandatory for SuperAdmin**. Every person has their own account; no shared logins, so "collected by" is trustworthy.
- Admin session cookie is scoped to `admin.neelkanthgym.in` only (not the parent domain), so the public site cannot read it. API CORS allows only the admin origin; public endpoints are separate and read-only.
- Role and **location checks are enforced on the server for every request**, not just hidden in the UI.
- Member data is visible only to staff who need it. Exports are permission-controlled and logged.
- Follow India's **DPDP Act 2023** expectations: collect only what is needed, keep consent flags, allow deletion or anonymisation on request, and document who can see what.
- HTTPS everywhere; secrets are not stored in the repository.

**Reliability**
- Automated **daily backups** with a tested restore, plus point-in-time recovery if the platform supports it.
- Public site must keep working if the CRM API is down (see 9.4).

**Performance and scale**
- Expected scale is small (hundreds to a few thousand members, 2 to a handful of branches). A simple, single-deployment architecture is enough; avoid over-engineering.

**Usability**
- Mobile-first, fast data entry, large tap targets, clear errors, English UI (Hindi labels could be added later).

**Accuracy**
- Dates and times in IST, financial year April to March, currency INR with ₹ and Indian digit grouping.
- All money calculations on integer paise.

**Hosting layout (to be finalised in the tech-stack step)**
- `neelkanthgym.in`: public site (existing).
- `admin.neelkanthgym.in`: CRM UI.
- `api.neelkanthgym.in`: backend API.

---

## 16. Phasing

### MVP (go-live target)
Auth and staff · locations · plans and per-location prices · members, trials and leads · sell, renew, extend, transfer · payments with receipts and void · cash close · dashboards and expiry lists · click-to-chat WhatsApp and templates · website manager (branches, hours, schedule, trainers, photos, notices) · one-off import · audit log.

### Phase 2
Coupon codes · automated WhatsApp or SMS sending (provider chosen then) · attendance check-in · lead capture from a website form · pause and freeze · personal-training packages · GST invoices if needed.

### Phase 3
Member app and member login · class booking · payments online · trainer commissions · expenses and POS.

---

## 17. Open questions

| # | Question | Suggested answer |
|---|---|---|
| Q1 | ~~Can two members share one phone number?~~ | **Resolved: no. Phone is unique (D10).** |
| Q2 | ~~Will trainers get CRM logins?~~ | **Resolved: yes, limited view for now (D13).** |
| Q3 | Should the joining fee exist at all, and what amount per branch? | Keep the feature; set to 0 if not used. |
| Q4 | ~~Location Admin discount limit?~~ | **Resolved: 5% (D14).** |
| Q5 | ~~Reminders without consent?~~ | **Resolved: nothing is sent for now; reminders are dashboard lists (D15).** Consent flag still stored for later. |
| Q6 | ~~Which branch does each imported member belong to?~~ | **Resolved: the import file has a `location` column (required).** |
| Q7 | ~~Plan list and prices per branch?~~ | **Resolved: same plan types, price per branch (D11).** The actual price list is still needed before go-live. |
| Q8 | Should plan prices be shown on the public website? | Optional later, via a public prices endpoint. |
| Q9 | What are the real Madhu Vihar schedule and trainer details? (Currently dummy data on the site.) | Enter them in the Website manager after launch. |
| Q10 | How many staff will have logins at launch? | Needed for planning only. |

---

## 18. Next step

Choose the **tech stack** (backend, database, auth, hosting, file storage) and design the **API and UI structure** from this spec. Once Section 17 is answered, this document becomes v1.0.
