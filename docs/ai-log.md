# AI use log

Fields follow the course: intent, boundary, verification, learning.

## AI-assisted changes

| Date | Task | AI produced | My independent check | Corrected / rejected |
|------|------|-------------|----------------------|----------------------|
| 2026-12-13 | Day 1 skeleton: `docker-compose.yml`, `pom.xml`, `application.yml`, Java main class, docs | Drafted all files | Started PostgreSQL with Docker, ran the app in IntelliJ, saw `Started FoodBridgeApplication`, Flyway connected to PostgreSQL 17.12, `/actuator/health` returned `UP` | Ports changed (5432 to 5435, 8080 to 8084); the default password replaced by my own in `.env`; run configuration created by hand because IntelliJ had not imported the Maven project |
| 2026-12-13 | Scope, claim and invariant wording | Drafted the claim, the invariant and a 10-day plan | Compared with the course slides (claim types, locker demo, rubric) | Switched the atomic boundary from a row lock to compare-and-set to match the lecture |
| 2026-12-13 | Day 2: `V1__init.sql`, `V2__seed_categories.sql`, `docs/02-context.md`, `docs/evidence/schema-constraints/checks.sql` | Drafted all four **without being able to run SQL** (no PostgreSQL available to the AI) | Ran the app: both migrations applied. Queried `flyway_schema_history`: two rows, `success = t`. Listed tables with `\dt`: all five present. Ran the checks and compared each result with its expected one: all matched | None needed; the script ran as written |
| 2026-12-18 | Day 3: registration, login, sessions, roles, 14 integration tests, decision map | Drafted all code and tests without being able to compile or run them | Compiled the project, ran the tests through Maven twice, read the failure report of the first run, checked that Flyway built the test database and that it was empty afterwards | One test assumed validation would trim an email; corrected the test and added a test for the rule. Moved `application-test.yml` from `src/main` to `src/test` |

**Limit (Day 2):** the checks show that PostgreSQL itself refuses invalid data, including a second approved
request for one donation. They do not show how the application behaves under concurrent requests, and a
direct SQL update does not set the donation to RESERVED.

**Limit (Day 1):** my check shows the skeleton runs on one machine. It does not show that another person
can run it from the README. That is tested on Day 9.

## Blockers (exact error, attempted fix, next action)

| # | Exact error / symptom | Cause found | Fix attempted and result | Next action |
|---|-----------------------|-------------|--------------------------|-------------|
| 1 | `Get-ChildItem : Parameter cannot be processed because the parameter name 'a' is ambiguous` (`ls -a`) | In PowerShell `ls` is an alias for `Get-ChildItem` | Used `ls -Force`: worked | Use PowerShell commands in all instructions |
| 2 | Green run arrow missing; run configuration had no module or main class | `backend/pom.xml` not imported as a Maven project because the opened folder was the parent | Add as Maven Project, reloaded Maven, set SDK 21: arrow appeared | Keep the IntelliJ project root at `foodbridge` and the Maven module at `backend` |
| 3 | `Failed to configure a DataSource: 'url' attribute is not specified and no embedded datasource could be configured` | `application.yml` was not on the classpath until the resources folder was recognised | Resources folder recognised, Maven reloaded, project rebuilt: next run connected | None |
| 4 | `netstat` showed port 5435 `LISTENING` | It was FoodBridge's own container (`docker ps`: `foodbridge-postgres` on 5435, `fixtura-db` on 5434) plus Docker's port forwarders | No change needed | None |
| 5 | `Web server failed to start. Port 8080 was already in use.` | `tasklist /FI "PID eq 5464"` showed Apache `httpd.exe` | Set `server.port: 8084`: Tomcat started on 8084 | Use 8084 in the UI proxy on Day 8 |
| 6 | `The term 'http://localhost:8084/actuator/health' is not recognized` | I pasted the URL into the terminal instead of a browser | Opened it in the browser and used `curl.exe`: returned `{"status":"UP"}` | None |
| 7 | `tasklist ... ERROR: The search filter cannot be recognized` | I typed the placeholder `<the PID>` literally | Used the real PID: worked | None |
| 8 | Day 2 migration lines (`Migrating schema ... version 1`) not visible in the screenshot; only the end of the log was captured | Log was scrolled to the bottom; the Flyway lines were further up | Queried `flyway_schema_history` instead: two rows, both `success = t` | Capture the Flyway lines or the history table as evidence |
| 9 | `docker : invalid command \evidence` | I ran only the second half of a piped PowerShell command, so Docker received a path fragment as a command | Copied the script into the container with `docker cp` and ran `psql -a -f /tmp/checks.sql`, saving output with `Tee-Object` | Prefer short, single-purpose commands |
| 10 | `git show HEAD`: `@@ -30,30 +30,6 @@` in `docs/04-evidence.md`, 24 lines deleted instead of the 3-line note I meant to remove | Edited the file in the IDE and removed more than intended; the "Also:" evidence line was among the deleted lines. I committed straight to `main`, so no review caught it | Read the commit diff, restored the file from `HEAD~1` on a branch, deleted only the re-run note, checked `git diff --stat` (about 4 lines) and merged by pull request | Check `git diff --stat` before every commit; use a branch and pull request even for small documentation changes |
| 11 | `application-test.yml` listed under `src/main/resources` in the project tree | I put the file in the wrong folder (the zip path was `src/test/resources`) | `Move-Item` to `backend\src\test\resources`, then a paths check | Run the paths check before every commit |
| 12 | `Invoke-RestMethod : Unable to connect to the remote server` | The backend was not running on port 8084 when the manual commands were run | Skipped the manual check; the tests are the evidence | Start the app first if a manual check is needed |
| 13 | `git commit` of 3 files listed `20 files changed` | `git add .` before the commit staged everything | `git reset --soft HEAD~1`, `git restore --staged .`, then three commits with named paths | Never use `git add .`; list the paths and read `git status --short` first |
| 14 | `Status expected:<201> but was:<400>` in `register_storesHashedPasswordAndLowercaseEmail` | The test sent an email with spaces; validation refuses it before the service trims it | Corrected the test and added `register_refusesEmailWithSurroundingSpaces` | None |

## Verification evidence

- `docker compose ps`: `foodbridge-postgres` healthy.
- App log: `HikariPool-1 - Start completed`, `Database version: 17.12`,
  `Successfully validated 0 migrations`, `Creating Schema History table`,
  `Tomcat started on port 8084`, `Started FoodBridgeApplication`.
- `http://localhost:8084/actuator/health` returned `{"status":"UP"}`.
- Day 2: `flyway_schema_history` shows version 1 `init` and version 2 `seed categories`, both `success = t`.
- Day 2: `\dt` lists `users`, `food_categories`, `food_donations`, `donation_requests`, `flyway_schema_history`.
- Day 2: `docs/evidence/schema-constraints/checks-output.txt` holds the check output (see `docs/04-evidence.md`).
- Day 3: `mvn test` compiled 14 main and 2 test source files. Flyway applied migrations 1 and 2 to a new `foodbridge_test` database, and Hibernate validated the entities against it.
- Day 3: run 1 had 12 of 13 authentication tests passing (see `docs/evidence/auth/run1-test-summary.txt`); run 2 is in `docs/evidence/auth/run2-test-summary.txt`.
