# Version 8: manual run of the web page

Run once, in one browser. Backend on port 8084, page on http://localhost:5173.
Use new email addresses each time (for example `donor1@example.com`). Save a screenshot at each step marked **[shot]**
in `docs/evidence/ui/` with the step number in the file name (for example `step-04-two-requests.png`).

| Step | Do this | Expect | Result |
|------|---------|--------|--------|
| 1 | Register a **donor** (`donor1@example.com`). | You are logged in and see "New listing" and "My listings". | |
| 2 | Publish a listing: any category, title "Fresh bread", quantity 10, unit "loaves", an address, a time tomorrow, allergens "gluten". | "Listing published." The listing appears with status AVAILABLE. **[shot]** | |
| 3 | Try to publish with the time in the past. | A red box with the server's message about the time. Nothing is published. | |
| 4 | Log out. Register a **receiver** (`receiver1@example.com`). | You see "Available food" with "Fresh bread". The donor's email and phone are not shown. | |
| 5 | Click "Request this", write a message, send. | "Request sent." Under "My requests" the request is PENDING. **[shot]** | |
| 6 | Click "Request this" on the same listing again. | A red box says you already have a request. | |
| 7 | Log out. Register a second **receiver** (`receiver2@example.com`) and send a request for the same listing. | PENDING under "My requests". | |
| 8 | Log out. Log in as the donor. Click "Requests" on "Fresh bread". | Two requests, both PENDING, with receiver names and messages. No email or phone. **[shot]** | |
| 9 | Approve receiver 1's request. | "Request approved..." The listing shows RESERVED. Receiver 1 is APPROVED, receiver 2 is REJECTED. There is no "Cancel listing" button any more. **[shot]** | |
| 10 | Log out. Log in as receiver 1. | "My requests" shows APPROVED and the pickup address. **[shot]** | |
| 11 | Log out. Log in as receiver 2. | "My requests" shows REJECTED and no address. "Available food" no longer lists the bread. | |
| 12 | Log in as the donor and publish a second listing. Cancel it. | "Listing cancelled." Status CANCELLED. | |
| 13 | Press F5 while logged in. | You stay logged in. | |
| 14 | Log out, then press the browser's Back button. | You are not shown any data; the login screen appears after the next action. | |

Write what you saw in the Result column. If a step does not match, do not change the expectation: write what happened.
