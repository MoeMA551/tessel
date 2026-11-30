# Tessel

Attendance and leave approvals for shift teams. Employees clock in and ask for time off; managers approve, with their own rules handling the routine cases.

- **Product design:** Thales Felini — [Tessel case study](https://thalesfelini.com/tessel)
- **Engineering:** Moe Myint Aung

> Status: **Sprint 2 — time off and approvals.** Employees ask for time off and see their balance; managers approve or deny from an inbox. Every change is written to an audit log.

## Try it

| Role | Email | Password |
| --- | --- | --- |
| Manager | aiko.tanaka@example.com | demo1234 |
| Employee | kenji.sato@example.com | demo1234 |

The login page also has one-click demo buttons. All people and data are made up: two teams, Front Desk (Aiko + 6 people) and Housekeeping (Daniel + 2 people).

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

Errors always look like `{"error": "a sentence a person can read"}`.

## Project layout

```
backend/    Spring Boot API, Flyway migrations in src/main/resources/db/migration
frontend/   React app (Vite)
Dockerfile  builds React, puts it inside the Spring Boot jar, runs it
docker-compose.yml, render.yaml, .github/workflows/ci.yml
```

## Next

Sprint 3: clock in and out, and explaining late or missed clock-ins.
