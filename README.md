# CampusConnect

A university event and club management system. Students discover and register
for campus events; organizers run their club and submit events for approval;
admins moderate events and manage users.

- **Backend:** Spring Boot 4.1.1 (Java 21), PostgreSQL, JWT auth, Flyway migrations
- **Frontend:** Next.js (App Router), TypeScript, Tailwind

---

## Architecture

```
frontend/  Next.js app (localhost:3000)
   -> calls the backend over HTTP, JWT in Authorization header
backend/   Spring Boot API (localhost:8080)
   -> PostgreSQL (localhost:5432)
```

There is no server-side session state - the backend is fully stateless (JWT
access tokens + rotating refresh tokens stored in the DB), and the frontend
keeps the current session in `localStorage`.

---

## Prerequisites

- Java 21
- Node.js 18+
- PostgreSQL running locally (a `docker-compose.yml` is provided as an
  alternative if you don't want to install it natively - see the comments in
  that file)
- Docker (only needed to run the backend integration tests)

---

## First-time setup

### 1. Database

Create an empty database for the app to use (name doesn't matter as long as
it matches step 2):

```sql
CREATE DATABASE campusconnect;
```

### 2. Backend environment

```
cd backend
cp .env.example .env
```

Edit `backend/.env` and fill in at minimum:

| Variable | Purpose |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | Your Postgres connection |
| `JWT_SECRET` | **Required.** Generate with `openssl rand -base64 64`. The backend refuses to start if it is missing, shorter than 32 bytes, or still the `.env.example` placeholder |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Creates an admin account on first startup (only way to get an ADMIN account - public registration can't create one) |

Everything else has a sane default for local dev (see `.env.example` for the
full list - mail settings, demo data seeding, upload directory, etc).

**Note:** `.env` is gitignored and loaded automatically at startup via
`spring.config.import` in `application.yml` - Spring Boot doesn't load `.env`
files on its own, this project wires it in explicitly.

### 3. Frontend environment

```
cd frontend
cp .env.example .env.local
```

Default (`NEXT_PUBLIC_API_URL=http://localhost:8080`) is correct if you're
running the backend on its default port.

### 4. Run both

```
# Terminal 1
cd backend
./mvnw spring-boot:run

# Terminal 2
cd frontend
npm install
npm run dev
```

Backend: http://localhost:8080 (API docs at `/swagger-ui.html` when
`API_DOCS_ENABLED=true` or the `dev` profile is active; off by default so
production doesn't publish a map of the API)
Frontend: http://localhost:3000

On startup, the backend automatically:
- runs Flyway migrations (`backend/src/main/resources/db/migration`) to bring the schema up to date
- creates the admin account from `ADMIN_EMAIL`/`ADMIN_PASSWORD` if it doesn't exist yet
- seeds demo data if `SEED_DEMO_DATA=true` **and** the database is empty (see below)

---

## Demo data & credentials

If you want the app populated with realistic sample data (clubs, events in
every status, student registrations) instead of starting from a blank slate,
set `SEED_DEMO_DATA=true` in `backend/.env` and start the backend against an
empty database. It's a one-time seed - it does nothing on a database that
already has at least one club.

**All seeded accounts use the password `Password123!`** (except the admin,
which uses whatever you set `ADMIN_PASSWORD` to).

| Role | Email | Notes |
|---|---|---|
| Admin | whatever `ADMIN_EMAIL` is set to | Full moderation access |
| Organizer | `bob@campus.edu` | Runs Debate Society |
| Organizer | `eve@campus.edu` | Runs Tech Innovators Club |
| Organizer | `frank@campus.edu` | Runs Cultural Fiesta Club |
| Organizer | `grace@campus.edu` | Runs Sports Arena Club |
| Student | `alice@campus.edu` | Registered for Debate Finals |
| Student | `carl@campus.edu` | No registrations - demos the empty state |
| Student | `dana@campus.edu` | Registered for Debate Finals |
| Student | `henry@campus.edu` | Registered for AI Workshop, Football |
| Student | `irene@campus.edu` | Registered for Cultural Night, Yoga Camp |
| Student | `jack@campus.edu` | Registered for AI Workshop, Football, Yoga Camp |

The seed also includes one **PENDING** event ("Campus Hackathon" - sits in the
admin approval queue), one **REJECTED** event, and one **CANCELLED** event, so
you can exercise every status without manually creating them.

---

## Workflows by role

### Student
1. Register at `/register` (role: Student) or log in with a seeded account.
2. Browse `/events` - filter by category, search, sort. Only `APPROVED`
   events are visible here.
3. Click into an event, hit **Register** (blocked once it's full or if you're
   already registered).
4. `/student/my-events` lists everything you've registered for.
5. `/student/profile` for account details.

### Organizer
1. Register at `/register` with role: Organizer - this also creates your club
   (name/description/contact email fields appear when you pick that role).
   Or log in with a seeded organizer account.
2. `/organizer/club` - edit your club's profile and upload a logo.
3. `/organizer/events/new` - create an event. It starts in `PENDING` and is
   invisible to students until an admin approves it.
4. `/organizer/events` - see all your events and their status; edit a
   `PENDING`/`APPROVED`/`REJECTED` event; cancel or delete. Editing a pending
   or rejected event (re)submits it for approval. On an approved event, only
   title/description/category changes send it back to `PENDING`;
   date/time/location/capacity changes apply immediately. Students already
   registered can still open the event while it's back in review.
5. `/organizer/events/[id]/registrations` - see who's registered for one of
   your events.

### Admin
1. Log in with the `ADMIN_EMAIL`/`ADMIN_PASSWORD` account.
2. `/admin/dashboard` - platform-wide counts (users, events by status,
   registrations).
3. `/admin/events` - approve or reject `PENDING` events (with an optional
   rejection reason), filter by status.
4. `/admin/users` - paginated user list, promote/demote roles, activate or
   deactivate accounts.

### Password reset (any role)
1. `/forgot-password` -> submit your email.
2. If `MAIL_HOST` is configured in `backend/.env`, you get a real email. If
   not (the default for local dev), the reset link is printed to the
   **backend console log** instead - copy it from there.
3. The link opens `/reset-password?token=...` to set a new password.

---

## Testing

```
cd backend && ./mvnw test             # unit + integration tests (needs Docker running)
cd backend && ./mvnw verify           # the same, plus the JaCoCo coverage check
cd frontend && npm test               # Vitest unit tests
cd frontend && npm run test:coverage  # the same, plus the coverage check
```

**Coverage floors.** CI fails if coverage drops below a floor:

| Part | Measured | Floor | Report |
|---|---|---|---|
| Backend | all of `src/main` (JaCoCo) | 50% lines, 60% branches | `backend/target/site/jacoco/index.html` |
| Frontend | `src/lib` only (V8) | 45% lines, 80% branches | `frontend/coverage/index.html` |

The floors sit a little under today's numbers, so they stop coverage from
sliding without blocking normal work. Raise them as tests are added; never
lower one to get a PR through. The frontend's components and pages have no
tests yet, so they are left out of the measurement for now. CI attaches both
HTML reports to every run as artifacts.

Backend tests come in two kinds:

- **Unit tests** (Mockito) for service logic - fast, no database.
- **Integration tests** (classes annotated `@IntegrationTest`) boot the whole
  app against a throwaway **PostgreSQL 16 in Docker** via
  [Testcontainers](https://testcontainers.com/). Flyway runs the real
  migrations and Hibernate validates the schema, so these also catch
  migration/entity mismatches. They include:
  - `ApiSecurityIntegrationTest` - role and ownership rules for every kind of
    endpoint through the real security filter chain, plus token revocation.
  - `RegistrationConcurrencyIntegrationTest` - 20 students register for a
    5-seat event simultaneously; exactly 5 must succeed (guards the row lock
    that prevents overbooking).

Docker Desktop (or another Docker engine) must be running for the
integration tests; the first run pulls the `postgres:16-alpine` image. CI
runs everything on every push/PR via GitHub Actions.

---

## Contributing workflow

The project follows GitHub Flow, with `Initial` as the main branch:

1. Branch from the latest `Initial`, one topic per branch, named after the
   change type: `feat/...`, `fix/...`, `test/...`, `chore/...`, `docs/...`.
2. Commit in small steps using [Conventional Commits](https://www.conventionalcommits.org/),
   e.g. `fix(backend): reject capacity below current registrations`.
3. Push and open a PR against `Initial`. The template asks what changed, why,
   and how it was tested.
4. Merge with **Squash and merge** once CI is green. The PR title becomes the
   single commit on `Initial`, so the `PR title` check requires it to be a
   Conventional Commit too.

`Initial` is protected: changes land only through a PR whose CI checks pass.

---

## Project structure notes

- **Schema migrations:** owned by Flyway (`backend/src/main/resources/db/migration/V*.sql`).
  Hibernate is set to `ddl-auto: validate` - it checks your entities match the
  schema but never auto-alters anything. To change the schema, add a new
  `V{next}__description.sql` file; never edit an already-applied one.
- **File uploads** (club logos, event banners) are stored under
  `backend/uploads/` and served at `/uploads/**`.
- **Security headers:** every frontend page is served with a Content Security
  Policy and related headers (`frontend/src/lib/security-headers.ts`).
  Scripts load only from the app itself, and network requests and images only
  from the app and `NEXT_PUBLIC_API_URL`. If you add a third-party script,
  font or API, add its origin there or the browser will block it. Why tokens
  still live in `localStorage`, and the plan to change that, is in
  [docs/adr/0001](docs/adr/0001-token-storage-in-the-browser.md).
- **Dependency updates:** Dependabot (`.github/dependabot.yml`) opens weekly
  PRs for Maven and npm and monthly PRs for GitHub Actions. Merge them only once CI is green.
- **`docker-compose.yml`** at the repo root is an *optional* alternative to a
  native Postgres install - it's not required and isn't wired to anything
  else automatically; see the comments in that file if you want to use it.

---

## Known limitations / roadmap

- Email is best-effort: without `MAIL_HOST` configured, password reset links
  only appear in the server log, not in a real inbox.
- Rate limiting on `/api/auth/login`, `/api/auth/register`,
  `/api/auth/forgot-password`, and `/api/auth/reset-password` is in-memory
  per-instance: 30 requests/min per IP+path (`AUTH_RATE_LIMIT_PER_MINUTE`),
  kept loose because a whole campus may share one NAT IP. Password guessing is
  throttled per account instead: 5 failed logins for the same email from the
  same IP lock that combination for 15 minutes, without affecting other
  students on the network. Both answer `429` with `Retry-After`. Fine for a
  single backend instance; a multi-instance deployment behind a load balancer
  would need a shared store (e.g. Redis). Behind a reverse proxy the client IP
  is taken from `X-Forwarded-For` (`FORWARD_HEADERS_STRATEGY`, default
  `native`).
- Single-server file storage for uploads (no CDN/object storage) - fine for a
  small deployment, not for scaling out to multiple backend instances.
