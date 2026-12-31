# Decisions log

| # | Date | Decision | Why | Revisit if |
|---|------|----------|-----|-----------|
| 1 | 2026-12-13 | Scope cut to one increment: donate, request, approve. | The course grades evidence, not features; 10-day limit. | Time remains after Version 9. |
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
| 27 | 2026-12-19 | Only an AVAILABLE listing can be cancelled. A RESERVED listing cannot be cancelled in the first version. | Cancelling a reservation is a second competing action that is outside the first increment. | Donors need to withdraw a reservation. |
| 28 | 2026-12-19 | Status changes use a compare-and-set query (`transitionIfOwnerAndStatus`): one statement that checks the owner and the current status and changes the status; the number of changed rows tells whether the caller won. | The same pattern will protect approval. Two cancels cannot both succeed. | The concurrency tests fail. |
| 29 | 2026-12-19 | Other users see a listing only while it is AVAILABLE and before its deadline; otherwise the answer is 404, not 403. Only the owner sees it in any state. | Nothing is revealed about withdrawn, reserved or expired listings. | A receiver needs to see the history of a request. |
| 30 | 2026-12-19 | Allergen information is required (the donor writes "unknown" if unknown). | The platform cannot certify safety, so the information must at least be stated. | - |
| 31 | 2026-12-19 | The collection deadline cannot be later than the expiry or use-by date. | Food must not be offered for collection after it expires. | - |
| 32 | 2026-12-19 | The API never returns a donor's email, phone or address; the donor appears as organisation name or full name. | Protects personal data (see D6 in the decision map). | Contact details must be shown after approval. |
| 33 | 2026-12-19 | Cancelling returns 200 with the updated listing, not 204. | The client can show the new state without another call. | - |
| 34 | 2026-12-19 | Errors use one JSON shape with the codes VALIDATION_FAILED (400), FORBIDDEN (403), NOT_FOUND (404) and INVALID_STATE (409). | One shape is easy for the client to handle and for tests to check. | - |
| 35 | 2026-12-19 | Tests empty the test database with `TRUNCATE ... RESTART IDENTITY CASCADE` on the three data tables (not on `food_categories` or Flyway's history). | A failed test cannot leave data that breaks the next test. | - |
| 36 | 2026-12-19 | Every change goes through a branch and a pull request that is merged into `main`. (A short-lived idea of pushing directly to `main` was dropped the same day.) | The pull request is the review step and keeps a readable history. | A second person joins, or the pull request step adds no value. |
| 37 | 2026-12-20 | Browsing shows only AVAILABLE listings before their deadline, soonest deadline first; filters: category and text (title or description, case-insensitive); pages of 1 to 50 (default 20). | The most urgent food is shown first, and the page size is bounded. | Receivers ask for sorting by distance or by newest. |
| 38 | 2026-12-20 | Filters are built with the JPA criteria API, and user text is escaped so `%` and `_` are ordinary characters. | A query with optional parameters can fail on PostgreSQL when a parameter is null. Escaping stops users from using wildcards. | - |
| 39 | 2026-12-20 | Creating a request first reads the donation with a shared row lock (`SELECT ... FOR SHARE`). | While a request is created, no approval or cancellation can change the listing; if one has just committed, the request sees the new status. This keeps "no waiting request on a reserved or cancelled listing" true. | The approval tests show the lock is unnecessary or causes deadlocks. |
| 40 | 2026-12-20 | A request for a listing that exists but is no longer available answers 409; an unknown listing answers 404. | The receiver most likely saw the listing earlier, so "no longer available" is clearer than "not found". | - |
| 41 | 2026-12-20 | Cancelling a listing rejects its PENDING requests in the same transaction. | A cancelled listing must not keep waiting requests. | Receivers should see a different status for this case. |
| 42 | 2026-12-20 | A receiver may send a new request after a rejection or a cancellation, but not while another request for the same listing is PENDING, APPROVED or COMPLETED. | Matches the partial unique index `one_live_request_per_receiver`. | - |
| 43 | 2026-12-20 | A receiver cannot withdraw a request yet, and a donor cannot yet list the requests for a listing. | Left for the approval version, to keep this version small. | - |
| 44 | 2026-12-21 | Version 6 writes approval as a plain read-then-write on purpose (check the state, then write without checking again). Version 7 replaces it. | To observe the failure before fixing it. The claim "exactly one approval wins" means little unless the unsafe version is seen to fail. | - |
| 45 | 2026-12-21 | A test seam, `ApprovalHook`, runs a test action between the check and the write. It does nothing in production. | A race that depends on timing cannot be tested reliably. The hook makes both approvals pass the check before either writes, every time. | The seam is removed if it is no longer needed after Version 7. |
| 46 | 2026-12-21 | One test drops the index `one_approval_per_donation` in the test database, runs the race, truncates the data and recreates the index in a `finally` block. | It shows what the application code does without the database backstop. The test database holds no data worth keeping. | The test is replaced by one that does not touch the schema. |
| 47 | 2026-12-21 | Approving a request sets the listing to RESERVED, the request to APPROVED and every other PENDING request of the listing to REJECTED, in one transaction. | This is the invariant: RESERVED if and only if exactly one request is APPROVED and none is PENDING. | - |
| 48 | 2026-12-21 | A donor sees each request's receiver name and message, not contact details. A receiver sees the pickup address only when the request is APPROVED. | Personal data is released only when it is needed. | Receivers and donors need to contact each other before pickup. |
| 49 | 2026-12-21 | The approval's atomic step is one conditional UPDATE on the listing: set RESERVED only if it is still AVAILABLE, belongs to the donor and its deadline has not passed. The number of rows changed (1 or 0) says who won. A loser gets 409 INVALID_STATE. | Compare-and-set. After a competing transaction commits, PostgreSQL READ COMMITTED checks the WHERE part again and finds the status changed. | The system runs on more than one database, or uses a stricter isolation level. |
| 50 | 2026-12-21 | After winning, the request is set from PENDING to APPROVED by a second conditional UPDATE. If it changes no row, an exception rolls back the whole transaction, including the change to the listing. | No half-done approval can be left behind. | - |
| 51 | 2026-12-21 | The reads at the start of an approval stay, but only for early exit and clear messages. Correctness does not depend on them. | Version 6 showed that a read followed by a write is not enough. | - |
| 52 | 2026-12-21 | The unsafe `forceStatus` methods and the two Version 6 tests that recorded the defect are removed. The index `one_approval_per_donation` stays as a second line of defence. | The Version 6 pull request and its saved test run keep the evidence of the defect. | - |
| 53 | 2026-12-22 | The web page is React 18 with Vite, written in plain JavaScript, with no router and no state library. The Vite dev server forwards `/api` to the backend on port 8084. | One address for page and API, so the session cookie works without CORS settings. Few dependencies to maintain. | The page grows beyond three screens. |
| 54 | 2026-12-22 | The backend gets a read-only `GET /api/categories`, open to any logged-in user. | The new-listing form and the browse filter need the category ids. | - |
| 55 | 2026-12-22 | The page decides what to show from the user's role, but every rule is still enforced by the backend. A hidden button is a convenience, not protection. | The backend is the only place that can be trusted. | - |
| 56 | 2026-12-22 | The page shows the API's error message and the message of each wrong field as they are. | One error shape for the whole API (decision 27), so one small component serves every form. | - |
| 57 | 2026-12-22 | The page has no automated tests in this version. It is checked by `npm run build` and by a written manual run with two kinds of users (docs/ui-manual-test.md). | Manual evidence is honest about how much was checked. Browser tests would be a project of their own. | The page grows, or a UI bug reaches a demo. |
| 58 | 2026-12-23 | The whole system is one image built in three stages: build the web page, build the backend with the page copied into it, run with a small Java runtime as a non-root user. The backend serves the page. | One process and one address (http://localhost:8084). The session cookie and the API share an origin. | The page needs its own servers, for example for caching or many users. |
| 59 | 2026-12-23 | The application container is in a Compose profile called `full`. `docker compose up -d` still starts only the database. | Development keeps running the backend from IntelliJ without a port clash on 8084. | - |
| 60 | 2026-12-23 | `application.yml` has no default for the database password. Without `POSTGRES_PASSWORD` the application does not start. | A default password in a public repository is a hidden way in. This closes the open item from Version 1. | - |
| 61 | 2026-12-23 | Inside Docker the application reaches the database as `postgres:5432` through `SPRING_DATASOURCE_URL`. The port 5435 on the host is only for tools on the development machine. | Two containers on one network use the service name and the container's own port. | - |
| 62 | 2026-12-23 | The image build skips the tests. | The tests need a running database. They are run before the build. | A build server with a database is available. |
| 63 | 2026-12-23 | The web page files, `/`, `/index.html`, `/favicon.ico` and `/assets/**`, are open to everyone. Everything under `/api` keeps its rules. | A person must see the login screen before logging in. The page contains no data. | - |
| 64 | 2026-12-23 | CSRF protection stays off (known risk). The page and the API now share one address, and the session cookie is SameSite=Lax. | Switching it on needs token handling in the page and in every test. That is a separate piece of work. | Before the system is used by real people. |
| 65 | 2026-12-23 | `.dockerignore` keeps `.env`, `.git`, `node_modules` and `target` out of the build. | The password in `.env` must not end up inside an image. | - |
| 66 | 2026-12-23 | The clean-clone check uses a fresh clone in another folder, an empty database volume and `scripts/smoke-test.ps1`. The output is saved as evidence. | It shows that the repository alone is enough, which the author's machine cannot show. | - |

## Known risks (not decisions)

- `application.yml` contains a fallback password (`change_me_locally`). If the environment
  variable is missing the app silently uses a known value. Planned fix: remove the default so
  startup fails loudly.
- The schema enforces "at most one approved request per donation". It cannot enforce "the donation
  is RESERVED exactly when one request is approved", because that spans two tables. That half
  depends on the compare-and-set `UPDATE` (Version 6-7) and its concurrency test.
- CSRF protection is off (decision 24). Anyone who can make a logged-in user's browser send a request
  could act as that user, limited only by `SameSite=Lax`. Must be re-enabled before delivery.
- Login has no limit on attempts, so a password can be guessed repeatedly. Not planned for the first version.
- Sessions are kept in memory: restarting the backend logs everyone out, and several instances would not share sessions.
- A user who is deactivated while logged in keeps the current session until it ends.
- The role tests use a simulated user, not a real login, and check only that security lets the request through or
  refuses it. The donation and request routes do not exist yet.
- Cancelling someone else's listing answers 403, which confirms that the listing exists. Accepted because available listings are visible anyway.
- The two-cancels-at-once test checks the final outcome (one 200, one 409). It cannot prove that the requests overlapped inside the database. The test `compareAndSet_firstCallWins_secondCallChangesNothing` shows the mechanism directly.
- The first run succeeded only on one machine. Reproducibility is unproven until the Version 9 clean-clone test.
- The race tests force the overlap with a hook. They show the outcome for those interleavings, not for every possible one.
- The guarantee holds for one application instance and one PostgreSQL database at READ COMMITTED. It was not tested with several instances, a database replica, or another isolation level.
- Approving is not safe to retry: if the answer is lost after a success, the donor's retry gets 409 because the request is already APPROVED.
- The donor chooses the receiver; there is no rule for fairness. A donor cannot reject one request without approving another, and a receiver cannot withdraw a request yet.
- The receiver's pickup address is shown to an approved receiver, but there is still no way to contact the donor or confirm a pickup.
- The web page was checked by hand only, in one browser, on a wide screen. Phones, screen readers and other browsers were not checked.
- When the 30-minute session ends, the next action returns the user to the login screen without saving what was typed.
- The system runs over plain HTTP, with a session cookie that is not marked Secure. It must not be exposed to the internet in this form.
- The images are not scanned for vulnerabilities and are not pinned to exact versions (tags only). The database volume has no backup.
- The clean-clone check covers one machine, one operating system and one Docker version.
