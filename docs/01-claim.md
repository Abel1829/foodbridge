# Claim

**Behaviour claim.** Given a donation that is AVAILABLE with two PENDING requests
from different receivers, when the owning donor's two approvals arrive at the same
time, then exactly one succeeds, the other gets 409, and the donation ends RESERVED
with one APPROVED request, the other REJECTED and none PENDING.

**Boundary.** One backend instance, one PostgreSQL, READ COMMITTED, authenticated
owner, listing not past its deadline.

**Would weaken it.** Any run with two APPROVED requests, or RESERVED with no
approved request, or a request left PENDING.

**Limit.** Does not establish multi-instance behaviour, safe retries after a
timeout, fairness, or any user benefit.

**Problem claim (unobserved).** Food businesses with surplus food experience avoidable
waste when they cannot find a receiver before the collection deadline. Not yet
observed; needs 2-3 donor or charity conversations.

**Outcome claim.** Deliberately not claimed.
