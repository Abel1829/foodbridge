# Evidence: schema constraints

**Question.** Does the database itself refuse invalid data, in particular a second approved request
for the same donation?

| File | Purpose |
|------|---------|
| `checks.sql` | Nine named tests (seven expected refusals, one expected success, one final-state query) |
| `checks-output.txt` | What PostgreSQL printed when the tests ran |
| `state.sql` | Lists applied migrations, tables, seed data and the `donation_requests` definition |
| `state-output.txt` | What PostgreSQL printed for `state.sql` |

Interpretation, limits and decision: `docs/04-evidence.md`.

## Re-run (PowerShell, from the project root, PostgreSQL container running, Flyway migrations applied)

Use the database user and name from your `.env`.

```powershell
docker exec foodbridge-postgres psql -U foodbridge_user -d foodbridge_db -c "SELECT count(*) FROM users;"
```
It must print `0`. Then:

```powershell
docker cp docs\evidence\schema-constraints\checks.sql foodbridge-postgres:/tmp/checks.sql
docker cp docs\evidence\schema-constraints\state.sql foodbridge-postgres:/tmp/state.sql
docker exec foodbridge-postgres sh -c "psql -a -U foodbridge_user -d foodbridge_db -f /tmp/checks.sql > /tmp/checks-output.txt 2>&1"
docker exec foodbridge-postgres sh -c "psql -a -U foodbridge_user -d foodbridge_db -f /tmp/state.sql > /tmp/state-output.txt 2>&1"
docker cp foodbridge-postgres:/tmp/checks-output.txt docs\evidence\schema-constraints\checks-output.txt
docker cp foodbridge-postgres:/tmp/state-output.txt docs\evidence\schema-constraints\state-output.txt
```

Writing the output inside the container and copying it out keeps the files plain UTF-8.
(Redirecting in PowerShell can produce UTF-16 files that look garbled on GitHub.)

## Check the result
```powershell
Select-String -Path docs\evidence\schema-constraints\checks-output.txt -Pattern "^psql:" | ForEach-Object { $_.Line }
```
Expect seven error lines naming: `ck_donations_quantity`, `ck_donations_status`, `ck_users_email_lc`,
`uq_users_email`, `one_live_request_per_receiver`, `one_approval_per_donation`, `food_donations_donor_id_fkey`.
The output must also contain `UPDATE 1` (first approval) and a final state of one `APPROVED`, one `PENDING`.
