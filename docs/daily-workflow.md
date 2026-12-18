# Daily workflow

The same routine is used every day. Each task ends with a commit, so the history shows the work step by step.

## The routine

| # | Task | Result | Commit |
|---|------|--------|--------|
| 1 | Start from an up-to-date `main` and create a branch (`git switch main`, `git pull`, `git switch -c feat/<topic>`) | A clean place to work | - |
| 2 | Write the scenario for the day (what should happen, given a state and an action) | The expected behaviour is written down first | - |
| 3 | Change build settings if needed (`pom.xml`, `application.yml`) | The project builds | `build: ...` |
| 4 | Write the main code | The feature exists | `feat: ...` |
| 5 | Write the tests | The behaviour is checked | `test: ...` |
| 6 | Run the tests and capture the evidence in `docs/evidence/<topic>/` | A saved record of what was observed | `docs: ... evidence` |
| 7 | Update the documents (decisions, evidence, AI log, README) | Documents match the code | `docs: ...` |
| 8 | Check paths and that no secret is staged (`git status`) | A clean commit | - |
| 9 | Push, open a pull request, review your own diff, merge | History shows reviewed work | - |
| 10 | `git switch main`, `git pull` | Local copy matches GitHub | - |

## What each day produces

| Day | Topic | Tests | Evidence folder | Documents to update |
|-----|-------|-------|-----------------|---------------------|
| 1 | Project set up | Health check | `docs/evidence/setup/` (optional) | README, decisions, AI log |
| 2 | Database schema | SQL rule checks | `evidence/schema-constraints` | 02-context, 04-evidence, decisions |
| 3 | Registration, login, roles | `AuthIntegrationTest` | `docs/evidence/auth/` | 03-decision-map, decisions, 04-evidence, AI log |
| 4 | Create and cancel donations | `DonationIntegrationTest` | `docs/evidence/donations/` | decisions, 04-evidence, AI log |
| 5 | Browse and request | `BrowseIntegrationTest`, `RequestIntegrationTest` | `docs/evidence/requests/` | decisions, 04-evidence, AI log |
| 6 | Approval, first the faulty read-then-write version | A test that shows the double approval | `docs/evidence/concurrent-approval/` | 04-evidence, AI log |
| 7 | Safe approval (compare-and-set) | Concurrency tests | `docs/evidence/concurrent-approval/` | 04-evidence, decisions, 01-claim |
| 8 | Minimal user interface | Manual run with two browsers | `docs/evidence/ui/` (screenshots) | README, decisions |
| 9 | Whole system in Docker, clean-copy run | Clean-clone check | `docs/evidence/clean-clone/` | README, 04-evidence |
| 10 | Final review | All tests | `docs/evidence/final/` | Project document, all logs |

## Evidence rules

- Evidence is what the system printed, saved without editing. If a result looks wrong, fix the cause and run again.
- Each evidence folder has a short README or a section in `04-evidence.md` with the question, the observation, the limits, and the decision.
- Never save passwords, tokens or the real `.env` in evidence.
