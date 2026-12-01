# Tessel

Attendance and leave approvals for shift teams. Employees clock in and ask for time off; managers approve, with their own rules handling the routine cases.

- **Product design:** Thales Felini — [Tessel case study](https://thalesfelini.com/tessel)
- **Engineering:** Moe Myint Aung

> Status: **Sprint 3 — clocking in and gaps.** Employees clock in and out; late, early and missed clock-ins become issues they explain (with an optional file); managers see who is in right now and review explanations. Time off and approvals from Sprint 2 work as before.

## Try it

| Role | Email | Password |
| --- | --- | --- |
| Manager | aiko.tanaka@example.com | demo1234 |
| Employee | kenji.sato@example.com | demo1234 |

The login page also has one-click demo buttons. All people and data are made up: two teams, Front Desk (Aiko + 6 people) and Housekeeping (Daniel + 2 people).

## Attendance rules

- Clock in up to 2 hours before a shift. More than 5 minutes after the start = a **late** gap; clocking out more than 5 minutes before the end = an **early leave** gap.
- A shift that ends with no clock-in becomes a **missed** gap (checked every 10 minutes and whenever someone opens the page).
- Gap life cycle: open → the employee explains (text + optional PDF/JPG/PNG up to 2 MB) → the manager accepts or rejects (rejecting needs a reason).
- Files are checked by their first bytes, not their name, stored in PostgreSQL, and only ever sent as downloads.
- Location: the browser sends it if allowed; the server records whether it was inside the site circle (150 m). `tessel.attendance.require-location=true` makes it mandatory; the demo leaves it off so anyone can try.
- Shift times are stored as exact moments (UTC) and shown in the site's time zone (Berlin).
- Demo rota: `DemoShiftGenerator` keeps two weeks of shifts for every team (early 07:00–15:00, late 15:00–23:00, day off). Sprint 5 replaces it with rotas managers build.

## Time-off rules

- Days off = Monday to Friday between the dates, minus public holidays (Berlin, 2026–2028). The form shows the count before you send.
- Vacation comes out of a yearly allowance (25 days, set in `application.yml`); unpaid leave doesn't.
- Available = allowance − taken − booked − waiting. Days used are added up from requests, never stored, so they can't drift.
- No requests in the past, across New Year, or overlapping your own waiting or approved time off.
- Managers only see and decide requests from their own team; another team's request answers 404. Denying needs a reason, which the employee sees.
- Every request, approval and denial writes a row to `audit_log` in the same transaction.
- Two managers deciding at once: optimistic locking (`version` column) makes the second one fail with 409 instead of overwriting.

## How login works

- Spring Security checks the email and BCrypt password hash, then keeps the login in a server session (`JSESSIONID`, HttpOnly cookie). JavaScript never sees a token it could leak.
- CSRF protection: the server sends an `XSRF-TOKEN` cookie and React returns it in the `X-XSRF-TOKEN` header on every POST.
- Roles are checked on the server for every request (`/api/employee/**` = employees, `/api/manager/**` = managers). React's route guards only decide which screen to show.
- A manager's team comes from their session, never from the request, so they can't ask for another team's data.

## Stack

| Part | Tools |
| --- | --- |
| Back end | Java 21, Spring Boot, Spring Data JPA |
| Database | PostgreSQL 16, Flyway migrations |
| Front end | React, TypeScript, Vite, MUI |
| Tests | JUnit 5, Mockito, MockMvc, Vitest, Testing Library |
| Delivery | Docker, GitHub Actions, Render |

## Run it locally

**Everything in Docker (easiest):**

```bash
docker compose up --build
```

Open http://localhost:8080 and log in with a demo account.

**For coding (hot reload):**

```bash
docker compose up db                 # 1. database only
cd backend && mvn spring-boot:run    # 2. API on :8080 (or run TesselApplication in IntelliJ)
cd frontend && npm install && npm run dev   # 3. React on :5173, /api is forwarded to :8080
```

## Tests

```bash
cd backend && mvn test       # unit tests, no database needed
cd backend && mvn verify     # + integration tests (needs `docker compose up db`)
cd frontend && npm test      # React tests
```

GitHub Actions runs all of them, plus lint and a production build, on every pull request.

## Deploy (Render)

1. Push this repo to GitHub.
2. In Render: **New → Blueprint**, pick the repo. `render.yaml` creates the web service and the database.
3. When the deploy finishes, open the service URL and log in with a demo account.

Check Render's current free-plan limits for the database before relying on it for demos.

## API

| Method | Path | Who | Returns |
| --- | --- | --- | --- |
| GET | `/api/health` | anyone | `200 {status, database, time}`, or `503` if the database is down |
| POST | `/api/auth/login` | anyone | form fields `username` (email), `password` → `200` user, or `401` |
| POST | `/api/auth/logout` | logged in | `204` |
| GET | `/api/auth/me` | logged in | `200 {id, fullName, email, role, teamName}`, or `401` |
| GET | `/api/employee/home` | employees | `200 {fullName, teamName, managerName}` |
| GET | `/api/manager/team` | managers | `200 {teamName, members: [{id, fullName, email}]}` |
| GET | `/api/employee/leave` | employees | `200 {balance, requests}` for this year |
| GET | `/api/employee/leave/days?start=&end=` | employees | `200 {days}` working days in the range |
| POST | `/api/employee/leave-requests` | employees | body `{type, startDate, endDate, note}` → `201`, or `400 {error}` |
| GET | `/api/manager/leave-requests?status=pending\|decided` | managers | own team's requests |
| POST | `/api/manager/leave-requests/{id}/approve` | managers | optional body `{reason}` → `200` |
| POST | `/api/manager/leave-requests/{id}/deny` | managers | body `{reason}` (required) → `200` |

| GET | `/api/employee/attendance` | employees | status, current/next shift, last 24 h of punches, gaps from 30 days |
| POST | `/api/employee/clock-in` · `/clock-out` | employees | optional body `{latitude, longitude}` → `200 {clockedIn, punch, shift, gap}`, or `409` |
| POST | `/api/employee/gaps/{id}/justify` | employees | multipart: `reason`, optional `file` → `200` |
| GET | `/api/employee/gaps/{id}/file` | employees | own attachment (download) |
| GET | `/api/manager/attendance/now` | managers | team members: `IN`, `LATE` or `OUT` |
| GET | `/api/manager/gaps/to-review` | managers | explanations waiting for a decision |
| POST | `/api/manager/gaps/{id}/accept` · `/reject` | managers | reject needs body `{reason}` |
| GET | `/api/manager/gaps/{id}/file` | managers | team member's attachment (download) |

Errors always look like `{"error": "a sentence a person can read"}`.

## Project layout

```
backend/    Spring Boot API, Flyway migrations in src/main/resources/db/migration
frontend/   React app (Vite)
Dockerfile  builds React, puts it inside the Spring Boot jar, runs it
docker-compose.yml, render.yaml, .github/workflows/ci.yml
```

## Next

Sprint 4: the manager's own auto-approval rules, with undo.
