# Decision map

This document lists the decisions that matter for FoodBridge and, for each one, who cares, who decides,
who carries the risk, and what would make us reconsider.

**People involved**

| Person or group | Interest |
|-----------------|----------|
| Donors (supermarkets, bakeries, restaurants, hotels, food groups) | Place surplus food before it expires, without promising it twice |
| Receivers (charities, community groups, individuals) | Find food that is really available, and not travel for nothing |
| Developer (me) | A small, correct, testable system delivered on time |
| Reviewer (supervisor or assessor) | A clear claim, honest evidence and stated limits |

## Decisions

| # | Decision | Who cares and why | Who decides | Who carries the risk if it is wrong | What would make us reconsider |
|---|----------|-------------------|-------------|--------------------------------------|-------------------------------|
| D1 | **Which receiver gets a donation** | Donors want a sensible choice. Receivers want to be chosen and to know quickly | The donor, for their own listing | The receivers who are rejected, and the chosen receiver if the system promises the food twice | Two approvals ever succeed for one donation. Donors report that they ignore requests. Complaints about fairness, which would suggest a first-come rule |
| D2 | **How the one-approval rule is protected** (single compare-and-set command plus a database index) | Everyone, because it prevents the double promise. The developer needs a design that is easy to explain and test | Developer | Receivers (wasted trip) and the project (a broken main claim) | The concurrency test fails. The system is ever run on several servers. Retries after a timeout become a real problem |
| D3 | **What is in the first version** (donate, request, approve) | Developer (time). Reviewer (a clear, testable scope) | Developer | Developer, through missed deadlines or an unfinished core | A day's work slips by more than one day. The core flow is finished early |
| D4 | **How users log in** (server sessions with Spring Security, passwords stored as BCrypt hashes) | All users, because accounts must be safe. Developer, because it must be simple to build and test | Developer | Users, if an account is taken over. Developer, if an insecure choice is found | The user interface is hosted on another address, or a mobile app is added. A security weakness is found. The CSRF protection is switched back on when the interface is built (see D8) |
| D5 | **Which roles exist and what each may do** (donor and receiver only) | Donors and receivers, who must not see or change each other's data | Developer | Users, whose data could be exposed if a role check is missing | An administrator is needed. A user must act in both roles |
| D6 | **What personal data is stored and shown** | Donors and receivers, who share contact details and addresses | Developer | The people whose details could be exposed | A pickup contact must be shown. A privacy requirement appears. Show contact details only after approval |
| D7 | **Who is responsible for food safety** (the platform does not certify food) | Receivers, who eat the food. Donors, who give it | The donor provides the information. The receiver checks it. The platform only displays it | Receivers (health). Donors (responsibility) | Any incident. A legal or organisational requirement for checks |
| D8 | **Switching CSRF protection off for now** | Users, whose logged-in browser could be tricked into sending a request | Developer | Users | The React interface is connected. The session cookie is used from another site. This must be re-enabled before the project is delivered |
| D9 | **Adding email notifications** (RabbitMQ and a worker) | Receivers, who would be told when a request is approved. The developer, who wants a clean change to show | Developer | Receivers who miss an approval, if it is never added | The core flow and tests are finished with time left. Donors report that receivers do not notice approvals |
| D10 | **Whether the problem is real enough to continue** | Developer, because effort should go where it is useful | Developer, with the reviewer's comments | Developer (wasted effort) | Conversations with donors and charities show that they already have a reliable way to place food |

## How to use this map

- When a trigger in the last column happens, the decision is reopened and the change is written in
  `decisions.md`, with the reason.
- A decision with no trigger would never be reviewed, so every decision above has at least one.
- Decisions D1 and D2 are the centre of the project. All the others support them.
