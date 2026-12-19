## Donations: create, view and cancel

**Claim tested.** A donor can create a valid listing, see their own listings and cancel an AVAILABLE listing. Invalid
listings are refused. Nobody else can cancel it, and a listing that is cancelled, reserved or expired is not shown to
other users. A donor's contact details are never returned.

**Method.** `DonationIntegrationTest` against the `foodbridge_test` database, started with Maven (`test` goal). The
result files are in `docs/evidence/donations/`.

**Tests (named by behaviour).** `create_savesAvailableListing_andHidesDonorContactDetails`, `create_refusesReceivers`,
`create_refusesInvalidQuantity`, `create_refusesMissingTitleAndMissingAllergenInfo`, `create_refusesDeadlineInThePast`,
`create_refusesUnknownCategory`, `create_refusesCollectionDeadlineAfterExpiry`, `mine_listsOnlyTheCallersListings`,
`detail_receiverSeesAvailableListing`, `detail_receiverGetsNotFoundForCancelledReservedOrExpiredListings`,
`detail_unknownIdIsNotFound`, `cancel_ownAvailableListing_succeeds`,
`cancel_someoneElsesListing_isForbidden_andChangesNothing`, `cancel_receiverIsForbidden`,
`cancel_alreadyCancelledListing_isConflict`, `cancel_reservedListing_isConflict_andStaysReserved`,
`cancel_unknownId_isNotFound`, `compareAndSet_firstCallWins_secondCallChangesNothing`,
`cancel_twiceAtTheSameTime_oneSucceedsOneConflicts`.

**Observed.** [Fill in from your run: how many of the 19 donation tests passed, how many failed, and the failure
messages if any. Point to `docs/evidence/donations/`.]

**Limits to state.** The roles in these tests are simulated, not real logins. The two-cancels test checks the outcome
only, not that the two requests overlapped inside the database. Browsing (the list of available listings) is not built
yet. Tests ran on one machine.

**Decision.** [Fill in after the run, for example: keep the compare-and-set pattern for approval.]

---

