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

## Known risks (not decisions)

- `application.yml` contains a fallback password (`change_me_locally`). If the environment
  variable is missing the app silently uses a known value. Planned fix: remove the default so
  startup fails loudly.
- The schema enforces "at most one approved request per donation". It cannot enforce "the donation
  is RESERVED exactly when one request is approved", because that spans two tables. That half
  depends on the compare-and-set `UPDATE` (Day 6-7) and its concurrency test.
- The first run succeeded only on one machine. Reproducibility is unproven until the Day 9
  clean-clone test.
