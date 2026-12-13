# Context

Checkpoint A asks for the context of the claim: actors, flow, boundary and constraint.

## Actors

| Actor | Who | What they want |
|-------|-----|----------------|
| **Donor** | Supermarket, bakery, restaurant, hotel, catering group or any organisation working directly with food | Place surplus food before it expires, without promising it twice |
| **Receiver** | Charity, community group or individual | Find food that is really still available, and not travel for nothing |
| **Developer (me)** | Solo student | A small, reproducible increment with evidence |

Not actors in the first increment: administrators, couriers, regulators, payment providers.

## The flow under test

1. Donor registers and publishes a listing (title, category, quantity, unit, pickup address,
   collection deadline, allergen information). Status `AVAILABLE`.
2. Receiver registers, browses listings that are `AVAILABLE` and not past their deadline,
   and requests one. The request is `PENDING`.
3. Donor sees the pending requests and approves one.
4. In one transaction: that request becomes `APPROVED`, the other requests for that donation
   become `REJECTED`, and the donation becomes `RESERVED`.
5. A second approval attempt for the same donation is refused with `409 Conflict`.

## Boundary

**Inside:** one Spring Boot backend, one PostgreSQL database, one backend instance, local machine.

**Outside (deliberately):** email and RabbitMQ, admin moderation, dashboards, advanced search,
handover confirmation, cancelling a reservation, payments, delivery, maps.

**Enforced in the database (Flyway `V1`):** positive quantity, valid statuses and roles, lowercase unique
emails, foreign keys, at most one approved request per donation, one live request per receiver per donation.

**Enforced only in application code (cannot be a simple constraint):** a donor cannot request their own
donation; only a receiver can request; only the owner can approve; a request must be for a listing that is
still `AVAILABLE` and before its deadline.

## Constraints

| Constraint | Effect |
|------------|--------|
| Food has a collection deadline | Listings expire. Expiry is checked when reading (`available_until > now()`); there is no background job. |
| 10 days, one developer | One thin increment; evidence matters more than features. |
| One instance, one database | Concurrency is tested with parallel threads on one instance. Multi-instance behaviour is not claimed. |
| No certification of food safety | The platform shows donor-provided expiry and allergen text; receivers must verify. |
| Approval is the donor's choice | Not first-come-first-served, so fairness is not claimed. |

## Assumptions (not yet observed)

- Donors have surplus food regularly and early enough for a receiver to collect it.
- Receivers check the platform often enough to see a listing in time.
- A donor reads the request list and decides, instead of ignoring it.

These belong to the **problem claim**. Nothing built so far tests them. They need conversations with
two or three donors or charities, planned after the build.

## Open questions

- Who decides when two receivers contact the same donor outside the platform?
- What should the receiver see when their request is rejected because another was approved?
- Should a reservation expire if the receiver does not collect? (Out of scope; noted for a later change.)
