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

## Known risks (not decisions)

- `application.yml` contains a fallback password (`change_me_locally`). If the environment
  variable is missing the app silently uses a known value. Planned fix: remove the default so
  startup fails loudly.
- The first run succeeded only on one machine. Reproducibility is unproven until the Day 9
  clean-clone test.
