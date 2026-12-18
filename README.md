# FoodBridge

Food businesses (supermarkets, bakeries, restaurants, hotels, food groups) offer
surplus food; receivers request it; the donor approves exactly one request.

**Core claim:** when two approvals for the same donation arrive at the same time,
exactly one succeeds and the donation is never promised to two receivers.
See `docs/01-claim.md`.

## Ports used on the development machine

| Service    | Host port | Why not the default |
|------------|-----------|---------------------|
| PostgreSQL | 5435      | 5432 and 5434 are used by other local projects |
| Backend    | 8084      | 8080 is used by Apache (`httpd.exe`) |

If these are taken on your machine, change them in `docker-compose.yml`
(left side of the mapping only) and `backend/src/main/resources/application.yml`.

## Prerequisites
- Java 21 (Temurin tested), Docker Desktop with Compose, Git.
- IntelliJ IDEA (bundled Maven is used; no Maven wrapper is committed).
- Node.js is needed only from Day 8 (UI).

## Run

1. Create your local settings file and choose your own password:
   ```powershell
   Copy-Item .env.example .env
   ```
   Edit `.env` and set `POSTGRES_PASSWORD`. `.env` is ignored by Git.

2. Start PostgreSQL:
   ```powershell
   docker compose up -d
   docker compose ps        # wait until the postgres container is "healthy"
   ```

3. Run the backend in IntelliJ:
   - Run configuration type **Application**, module `foodbridge-backend`,
     main class `com.foodbridge.FoodBridgeApplication`,
     working directory `backend`, environment variables loaded from the `.env` file.
   - Or from a terminal with Maven installed:
     ```powershell
     cd backend
     mvn spring-boot:run
     ```
     (set `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` in the shell first)

4. Check it:
   ```powershell
   curl.exe http://localhost:8084/actuator/health
   ```
   Expected: `{"status":"UP"}`

## Stop and reset
- Stop, keep data: `docker compose down`
- Stop and **delete the database** (also needed after changing the password in `.env`):
  `docker compose down -v`

## Tests
Tests use their own database so development data is never touched. Create it once (use your own user and database names):
```powershell
docker exec foodbridge-postgres psql -U foodbridge_user -d foodbridge_db -c "CREATE DATABASE foodbridge_test;"
```
Then run from the `backend` folder, or from IntelliJ (working directory must be `backend`):
```powershell
cd backend
mvn test
```
Settings are read from the project's `.env` file.

## Database schema
The schema is owned by Flyway migrations in `backend/src/main/resources/db/migration`.
Hibernate only validates it. See `docs/flyway.md`.

## Documentation
| File | Content |
|------|---------|
| `docs/01-claim.md` | Claim, boundary, limits |
| `docs/03-decision-map.md` | Key decisions: who cares, who decides, who carries the risk |
| `docs/02-context.md` | Actors, flow, boundary, constraints, assumptions |
| `docs/04-evidence.md` | What was run, what was observed, and the limits |
| `docs/evidence/` | Raw evidence by topic, each folder with a README to re-run it |
| `docs/flyway.md` | How database migrations work in this project |
| `docs/decisions.md` | Decisions and reasons |
| `docs/ai-log.md` | AI use and blockers |

## Status
- Day 1: verified on one machine (Windows, IntelliJ IDEA, Java 21, Docker Desktop).
  Backend starts, connects to PostgreSQL 17, Flyway runs (0 migrations),
  `/actuator/health` returns `UP`.
- **Not yet verified on a clean clone.** Planned for Day 9.
- Day 2: Flyway migrations `V1` (four tables, constraints, approval-backstop index) and `V2` (categories)
  applied; schema constraint tests passed (`docs/04-evidence.md`).
- Day 3: registration, login with server-side sessions, and role rules; authentication integration tests
  (`docs/04-evidence.md`).
- Not built yet: donations, requests, approval logic, UI.
