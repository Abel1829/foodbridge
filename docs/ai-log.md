# AI use log

Fields follow the course: intent, boundary, verification, learning.

## AI-assisted changes

| Date | Task | AI produced | My independent check | Corrected / rejected |
|------|------|-------------|----------------------|----------------------|
| 2026-12-13 | Day 1 skeleton: `docker-compose.yml`, `pom.xml`, `application.yml`, Java main class, docs | Drafted all files | Started PostgreSQL with Docker, ran the app in IntelliJ, saw `Started FoodBridgeApplication`, Flyway connected to PostgreSQL 17.12, `/actuator/health` returned `UP` | Ports changed (5432 to 5435, 8080 to 8084); the default password replaced by my own in `.env`; run configuration created by hand because IntelliJ had not imported the Maven project |
| 2026-12-13 | Scope, claim and invariant wording | Drafted the claim, the invariant and a 10-day plan | Compared with the course slides (claim types, locker demo, rubric) | Switched the atomic boundary from a row lock to compare-and-set to match the lecture |

**Limit:** my check shows the skeleton runs on one machine. It does not show that another person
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

## Verification evidence

- `docker compose ps`: `foodbridge-postgres` healthy.
- App log: `HikariPool-1 - Start completed`, `Database version: 17.12`,
  `Successfully validated 0 migrations`, `Creating Schema History table`,
  `Tomcat started on port 8084`, `Started FoodBridgeApplication`.
- `http://localhost:8084/actuator/health` returned `{"status":"UP"}`.
