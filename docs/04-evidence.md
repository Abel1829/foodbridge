# Evidence

Each entry follows the course pattern: claim, evidence, limit, decision.
Raw files are stored by topic under `docs/evidence/<topic>/`.

---

## Schema constraints (database-level)

**Claim tested.** The database refuses invalid data and, in particular, a second approved request for
the same donation, without any help from application code.

**Method.** Flyway applied `V1__init.sql` and `V2__seed_categories.sql`. The script
`docs/evidence/schema-constraints/checks.sql` was run with `psql` inside the PostgreSQL 17 container.
The printed output is `docs/evidence/schema-constraints/checks-output.txt`, and the schema state is
`state-output.txt`. Steps to re-run: `docs/evidence/schema-constraints/README.md`.

**Observations**

| Test (name in the output) | Expected | Observed | Constraint |
|---------------------------|----------|----------|-----------|
| `quantity-must-be-positive` | Refused | Refused | `ck_donations_quantity` |
| `donation-status-must-be-known` | Refused | Refused | `ck_donations_status` |
| `email-must-be-lowercase` | Refused | Refused | `ck_users_email_lc` |
| `email-must-be-unique` | Refused | Refused | `uq_users_email` |
| `receiver-cannot-request-twice` | Refused | Refused | `one_live_request_per_receiver` |
| `first-approval-allowed` | Allowed | `UPDATE 1` | - |
| **`second-approval-refused`** | **Refused** | **Refused: `duplicate key ... "one_approval_per_donation"`** | **`one_approval_per_donation`** |
| `donor-with-donations-cannot-be-deleted` | Refused | Refused | `food_donations_donor_id_fkey` |

Final state: receiver A `APPROVED`, receiver B `PENDING`.

*Status of this table:* the results above come from the first run of the same tests (when they were
numbered 1 to 8). After renaming the tests, re-run `checks.sql` and confirm the new
`checks-output.txt` shows the same results before relying on this table.

Also: `flyway_schema_history` lists version 1 `init` and version 2 `seed categories`, both `success = t`;
`\dt` lists `users`, `food_categories`, `food_donations`, `donation_requests`, `flyway_schema_history`.

**What would have weakened the claim.** `second-approval-refused` succeeding. It did not.

**Limits (what this does not establish).**
- It is a direct SQL update on one connection. It says nothing about concurrent transactions or about
  how the application behaves.
- The donation's status stayed `AVAILABLE` after the first approval. The schema enforces "at most one
  approved request", not "the donation is `RESERVED` when one request is approved". That second half
  spans two tables and depends on the compare-and-set `UPDATE` planned for the approve feature.
- The script was written without the AI being able to run it, and passed on first execution on one
  machine. That does not show it would pass elsewhere.
- Identity values are not contiguous because sequences are not rolled back. This is normal.

**Decision.** Keep the partial unique index as the backstop. Build the compare-and-set approval and the
concurrency test next. First write the naive read-then-write version and show it fails, then replace it.

---

## Concurrent approval (to be completed)

Folder: `docs/evidence/concurrent-approval/`.
Planned: a naive approve that reads then writes, with a test of two simultaneous approvals showing a double
approval; then the atomic `UPDATE ... WHERE status = 'AVAILABLE'` version showing exactly one winner and one
`409`. Limits to state: one instance, one database, no retry safety, no fairness.
