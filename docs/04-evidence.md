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

## Concurrent approval (to be completed)

Folder: `docs/evidence/concurrent-approval/`.
Planned: a naive approve that reads then writes, with a test of two simultaneous approvals showing a double
approval; then the atomic `UPDATE ... WHERE status = 'AVAILABLE'` version showing exactly one winner and one
`409`. Limits to state: one instance, one database, no retry safety, no fairness.
