# Decisions log

| # | Date | Decision | Why | Revisit if |
|---|------|----------|-----|-----------|
| 1 | 2026-12-13 | Scope cut to one increment: donate, request, approve. | Course grades evidence, not features; 10-day limit. | Time remains after Day 9. |
| 2 | 2026-12-13 | Compare-and-set `UPDATE ... WHERE status='AVAILABLE'` as the atomic boundary. | Matches lecture pattern; simple to defend; PostgreSQL READ COMMITTED re-checks the WHERE. | The concurrency test fails. |
| 3 | 2026-12-13 | Flyway owns the schema; Hibernate `ddl-auto: validate`. | Constraints are part of the evidence and must be versioned. | - |
| 4 | 2026-12-13 | RabbitMQ and email worker deferred. | Not needed for the claim. | Checkpoint D (architecture change). |
