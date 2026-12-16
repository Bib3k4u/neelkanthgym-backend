# Neelkanth Gym — Staff Console (frontend)

Admin UI for Super admins, Location admins and Trainers. Next.js 16 (App Router), React 19, Tailwind CSS 4,
TanStack Query, react-hook-form + zod, `react-icons` (Lucide set only). Talks to the Spring Boot API in `../backend`.

## Run locally

```bash
# 1. backend (needs Postgres and backend/.env filled in)
cd backend && mvn spring-boot:run

# 2. frontend
cd frontend
cp .env.example .env.local     # NEXT_PUBLIC_API_URL, NEXT_PUBLIC_GOOGLE_CLIENT_ID
npm install
npm run dev                    # http://localhost:3000
```

In Google Cloud Console, the OAuth client must list `http://localhost:3000` under **Authorized JavaScript origins**
(and `https://admin.neelkanthgym.in` in production). The backend `.env` needs `CORS_ALLOWED_ORIGINS=http://localhost:3000`,
`GOOGLE_CLIENT_IDS`, and the `BOOTSTRAP_SUPERADMIN_*` values; the first sign-in with that Google email becomes the Super admin.

## Scripts

| Command             | What it does          |
| ------------------- | --------------------- |
| `npm run dev`       | Dev server            |
| `npm run build`     | Production build      |
| `npm run lint`      | ESLint                |
| `npm run typecheck` | `tsc --noEmit`        |
| `npm test`          | Vitest unit tests     |

## Structure

```
src/app/            routes ((auth)/login, (app)/dashboard|locations|staff|plans|profile)
src/components/ui/  design-system primitives (Button, Card, fields, Modal, Table, Toast, ...)
src/components/layout/  AppShell, Sidebar, BottomNav, SectionTabs, UserMenu, navigation.ts (one list drives the sidebar, the phone tab bar and the page tabs)
src/features/<x>/   hooks (React Query), schemas (zod), feature components
src/lib/            api client (single-flight token refresh), formatting, permissions, forms
```

## Conventions

- **Theme**: tokens in `globals.css` (same as the public site); dark by default, `data-theme="light"` toggles. Use the token
  utilities (`bg-elevated`, `text-muted`, `border-line`, `text-accent-ink`), never hard-coded colours.
- **Spacing**: cards `p-5 sm:p-6`; page sections `gap-6`; form fields `gap-5`; controls `h-11` (filters `h-10`). Use `Card`, `PageHeader`, `Modal`.
- **Icons**: only `react-icons/lu`.
- **Auth**: the access token lives in memory; the refresh cookie is HttpOnly. Refresh is single-flight, because the backend treats a
  re-used refresh token as theft.
- **Permissions**: hide UI with `useAuth().can("X")`, but the API is the real gate.
