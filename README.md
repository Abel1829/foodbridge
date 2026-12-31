# FoodBridge

Food businesses (supermarkets, bakeries, restaurants, hotels, food groups) offer surplus food; receivers request it;
the donor approves exactly one request.

**Core claim:** when two approvals for the same donation arrive at the same time, exactly one succeeds and the donation is
never promised to two receivers. See `docs/01-claim.md`.

## Ports used on the development machine

| Service    | Host port | Why not the default |
|------------|-----------|---------------------|
| PostgreSQL | 5435      | 5432 and 5434 are used by other local projects |
| Application (backend and web page) | 8084 | 8080 is used by Apache (`httpd.exe`) |
| Web page, development server only | 5173 | Vite default |

If these are taken on your machine, change the left side of the mappings in `docker-compose.yml`
(and the matching values in `backend/src/main/resources/application.yml` and `frontend/vite.config.js`).

## Prerequisites
- Docker Desktop with Compose, Git.
- To run from IntelliJ: Java 21 (Temurin tested) and IntelliJ IDEA (its bundled Maven is used).
- To run the web page in development: Node.js 18 or newer.

## First step for every way of running
```powershell
Copy-Item .env.example .env
```
Edit `.env` and set `POSTGRES_PASSWORD`. `.env` is ignored by Git. The application will not start without it.

## A. Whole system in Docker (one address)
```powershell
docker compose --profile full up -d --build
docker compose ps          # wait until both containers are "healthy"
```
Open http://localhost:8084. Check: `curl.exe http://localhost:8084/actuator/health` returns `{"status":"UP"}`.
A quick end-to-end check of the running system: `powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1`.

## B. Development (database in Docker, backend in IntelliJ, page with hot reload)
1. `docker compose up -d` starts only the database.
2. In IntelliJ run `com.foodbridge.FoodBridgeApplication` (module `foodbridge-backend`, working directory `backend`,
   environment variables loaded from the `.env` file).
3. In a second terminal: `cd frontend`, `npm install`, `npm run dev`, then open http://localhost:5173.

## Stop and reset
- Stop, keep data: `docker compose down`
- Stop and **delete the database** (also needed after changing the password in `.env`): `docker compose down -v`

## Tests
Tests use their own database so development data is never touched. Create it once (use your own user and database names):
```powershell
docker exec foodbridge-postgres psql -U foodbridge_user -d foodbridge_db -c "CREATE DATABASE foodbridge_test;"
```
Then run from IntelliJ (Maven tool window, `test`; working directory must be `backend`) or:
```powershell
cd backend
mvn test
```
Settings are read from the project's `.env` file. The image build does not run the tests.

## Database schema
The schema is owned by Flyway migrations in `backend/src/main/resources/db/migration`.
Hibernate only validates it. Migration files must keep LF line endings (see `.gitattributes` and `docs/flyway.md`):
Flyway treats a changed file, even a changed line ending, as a changed migration.

## Documentation
| File | Content |
|------|---------|
| `docs/01-claim.md` | Claim, boundary, limits |
| `docs/02-context.md` | Actors, flow, boundary, constraints, assumptions |
| `docs/03-decision-map.md` | Key decisions: who cares, who decides, who carries the risk |
| `docs/04-evidence.md` | What was run, what was observed, and the limits |
| `docs/evidence/` | Raw evidence by topic |
| `docs/flyway.md` | How database migrations work in this project |
| `docs/decisions.md` | Decisions and reasons |
| `docs/workflow.md` | How work is done: branch, tests, evidence, pull request |
| `docs/ui-manual-test.md` | Manual run of the web page |
| `docs/clean-clone-check.md` | Starting the system from a fresh clone |
| `docs/ai-log.md` | AI use and blockers |

## Status
- Version 1: project set up. Version 2: database schema. Version 3: registration, login, roles.
- Version 4: donations. Version 5: browsing and requests.
- Version 6: approval written as read-then-write (the defect is recorded by tests). Version 7: approval with compare-and-set.
- Version 8: web page. Version 9: Docker for the whole system.
- The clean-clone check (`docs/clean-clone-check.md`) is verified only when its evidence is in `docs/evidence/clean-clone/`.
- Known limits are listed in `docs/decisions.md`.
