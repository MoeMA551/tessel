# Tessel

Attendance and leave approvals for shift teams. Employees clock in and ask for time off; managers approve, with their own rules handling the routine cases.

- **Product design:** Thales Felini — [Tessel case study](https://thalesfelini.com/tessel)
- **Engineering:** Moe Myint Aung

> Status: **Sprint 0 — skeleton online.** React, Spring Boot and PostgreSQL talk to each other, tests run on every pull request, and the app deploys as one Docker image.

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

Open http://localhost:8080. The status card should say **API: up** and **Database: up**.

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
3. When the deploy finishes, open the service URL: the status card should show both checks as up.

Check Render's current free-plan limits for the database before relying on it for demos.

## API

| Method | Path | Returns |
| --- | --- | --- |
| GET | `/api/health` | `200 {status: "ok", database: "up", time}`, or `503` with `database: "down"` |

## Project layout

```
backend/    Spring Boot API, Flyway migrations in src/main/resources/db/migration
frontend/   React app (Vite)
Dockerfile  builds React, puts it inside the Spring Boot jar, runs it
docker-compose.yml, render.yaml, .github/workflows/ci.yml
```

## Next

Sprint 1: login with two roles (employee, manager) and made-up seed data.
