# Decisions log

| # | Date | Decision | Why | Revisit if |
|---|------|----------|-----|-----------|
| 1 | 2026-12-13 | Scope cut to one increment: donate, request, approve. | The course grades evidence, not features; 10-day limit. | Time remains after Day 9. |
| 2 | 2026-12-13 | Compare-and-set `UPDATE ... WHERE status='AVAILABLE'` is the atomic boundary, with a partial unique index as backstop. | Matches the lecture pattern; simple to defend; PostgreSQL READ COMMITTED re-checks the WHERE after waiting for the other transaction. | The concurrency test fails. |
| 3 | 2026-12-13 | Flyway owns the schema; Hibernate `ddl-auto: validate`. | Constraints are part of the evidence and must be versioned and repeatable. See `docs/flyway.md`. | Never in this project. |
| 4 | 2026-12-13 | RabbitMQ and the email worker are deferred. | Not needed for the claim. | Checkpoint D (architecture change). |
| 5 | 2026-12-13 | PostgreSQL uses host port 5435. | 5432 and 5434 are used by other local projects (checked with `netstat` and `docker ps`). | The other projects move. |
| 6 | 2026-12-13 | Backend uses port 8084. | 8080 is used by Apache `httpd.exe` (checked with `netstat` and `tasklist`). | Apache is stopped or moved. |
| 7 | 2026-12-13 | The database password lives in an untracked `.env`; `.env.example` holds a placeholder. IntelliJ loads `.env` in the run configuration. | A password in Git history is hard to remove, and the DB port is reachable on the local network. | Secrets manager when deployed. |
| 8 | 2026-12-13 | No Maven wrapper committed; IntelliJ's bundled Maven is used. | Single developer on one IDE. | Another person must run the project, or CI is added (Checkpoint E). |
| 9 | 2026-12-13 | Spring Boot 3.5.0 chosen from memory, not verified against start.spring.io. | It started and ran correctly. | A dependency warning or CVE appears. |
| 10 | 2026-12-13 | Partial unique index `one_approval_per_donation` on `donation_requests (donation_id) WHERE status IN ('APPROVED','COMPLETED')`. | Database-level backstop for the central rule. Verified by the test `second-approval-refused` in `docs/evidence/schema-constraints/checks-output.txt`. | The concurrency test shows the application guard is enough and the index causes problems. |
| 11 | 2026-12-13 | `EXPIRED` is not a stored donation status; expiry is decided at read time (`available_until > now()`). | No background job; correct whenever it is read. | A report needs historical expired listings. |
| 12 | 2026-12-13 | A request is for the whole listing; there is no `requested_quantity`. | Partial quantities add a second competing rule unrelated to the claim. | Donors need to split large donations. |
| 13 | 2026-12-13 | Second index `one_live_request_per_receiver` on `(donation_id, receiver_id)` for live requests. | A receiver cannot hold two live requests for one donation. Verified by the test `receiver-cannot-request-twice`. | Re-requesting after rejection must be allowed while a request is still live. |
| 14 | 2026-12-13 | Seed data in its own migration `V2__seed_categories.sql`. | Structure and data changes stay separate; shows the "never edit an applied migration" rule. | - |
| 15 | 2026-12-13 | Evidence is stored by topic (`docs/evidence/<topic>/`), with named tests and a README to re-run it. | A reader can find the evidence for a claim without knowing which day it was produced; tests named by behaviour are readable in the output. | Evidence grows beyond one folder per topic. |
| 16 | 2026-12-13 | Evidence output is written inside the container and copied out with `docker cp`. | PowerShell redirection can write UTF-16, which looks garbled on GitHub. | CI produces the evidence. |
| 17 | 2026-12-18 | Login uses server-side sessions (Spring Security), not JWT. | One application, one browser client: simpler and no token storage to manage. | The interface is hosted on another address, or a mobile app is added. |
| 18 | 2026-12-18 | Passwords are stored as BCrypt hashes; the minimum length is 8 and the maximum 72. | BCrypt only uses the first 72 bytes. | A stronger password policy is required. |
| 19 | 2026-12-18 | Login returns the same 401 message for an unknown email, a wrong password and a deactivated account. | Does not reveal which emails have accounts. | - |
| 20 | 2026-12-18 | Registration does not log the user in; the user logs in afterwards. | Keeps registration and login as two separate, testable steps. | The interface needs a one-step sign-up. |
| 21 | 2026-12-18 | Only DONOR and RECEIVER can register. ADMIN is not allowed by the database or the API. | The administrator role is outside the first version. | An administrator is added. |
| 22 | 2026-12-18 | Role rules for the later donation and request routes are written now in `SecurityConfig` (URL rules). Owner checks stay in the services. | Role separation can be tested before the routes exist. | The route names change. |
| 23 | 2026-12-18 | Tests use their own database `foodbridge_test` in the same PostgreSQL container, with settings read from `.env`. | Tests never touch development data. Testcontainers was not used because of possible incompatibility with the installed Docker version. | Tests run in CI, or Testcontainers is confirmed to work. |
| 24 | 2026-12-18 | CSRF protection is switched off for now; the session cookie is `SameSite=Lax` and `HttpOnly`. | Avoids extra setup before there is a browser client. See D8 in `docs/03-decision-map.md`. | The React interface is connected (must be re-enabled before delivery). |
| 25 | 2026-12-18 | There is no catch-all exception handler. | Unknown faults must stay visible instead of being hidden as a generic error. | - |
| 26 | 2026-12-18 | An email with spaces around it is refused (400); the client must send it trimmed. The service lowercases emails. | Found by the first test run: validation runs before the service trims. | The interface must be forgiving about spaces. |

## Known risks (not decisions)

- `application.yml` contains a fallback password (`change_me_locally`). If the environment
  variable is missing the app silently uses a known value. Planned fix: remove the default so
  startup fails loudly.
- The schema enforces "at most one approved request per donation". It cannot enforce "the donation
  is RESERVED exactly when one request is approved", because that spans two tables. That half
  depends on the compare-and-set `UPDATE` (Day 6-7) and its concurrency test.
- CSRF protection is off (decision 24). Anyone who can make a logged-in user's browser send a request
  could act as that user, limited only by `SameSite=Lax`. Must be re-enabled before delivery.
- Login has no limit on attempts, so a password can be guessed repeatedly. Not planned for the first version.
- Sessions are kept in memory: restarting the backend logs everyone out, and several instances would not share sessions.
- A user who is deactivated while logged in keeps the current session until it ends.
- The role tests use a simulated user, not a real login, and check only that security lets the request through or
  refuses it. The donation and request routes do not exist yet.
- The first run succeeded only on one machine. Reproducibility is unproven until the Day 9 clean-clone test.
