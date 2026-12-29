# When to check for progress

Run `JARS=/absolute/jars KERNEL=/checkout/kernel/src/main/kotlin/studio/kernel bash check.sh`
here. Use the JDK 21 and existing jars listed in P44.04 and its four kernel sources at
`5318a2bce38e7d2a08aaed51390d89613e977155`. Keep P43.09 and P44.02 through P44.05
alongside. This isolated JVM build uses their proposal sources including Order.

Use one coordinator per title on a serialized app writer. All eligibility readers
are synchronous, side-effect-free and non-reentrant. Supply monotonic nonnegative
elapsed milliseconds. Run hooks outside input handling and after the title session
closes. Drop overlaps. Cancel on departure or invalidation. Retire the selection
before any change to player session, client, title, edition, consent, local revision
or eligibility. Never reuse an old selection. Keep it stable between changes.
Supply only that player's verified, committed active slot and summary. Exclude
retained or uncertain copies. Never inherit another account's save or permission.

Start and successful sign-in can observe but cannot send. Episode end and
background may send on a policy decision for the exact conditional offer.
Every attempt holds uploads for a minute after return, including cancellation.
Lookup, proof and upload failures defer work until a later natural moment.
No retry is scheduled. Confirmations track a player and an immutable revision.
A missing local slot can return a metadata-only welcome review.
Fresh-install restore without sync consent remains the separate P44.11 path.

For an occupied remote slot, supply read-only P44.06 inspection of the original
offer and P44.03 comparison of the same verified edition, local against remote.
Return null for refusal, missing evidence or stale selection. Recheck eligibility
at every suspension. Tests script the order. Revalidate reviews on the title page
before acting. Preserve both copies until a verified decision, retention and
successful atomic installation. This draft does no local writes or deletion.
It never initiates sign-in or achievement reporting.

## Open before activation

A newly empty remote can be an intentional deletion. P44.05 normally permits
upload to an empty slot. Here a previously confirmed unchanged revision stays
quiet for the same player even after a fresh lookup or renewed selection.
Keep the same Local object for the lifetime of that committed revision.
A new committed revision is eligible at a later natural moment. Test deletion
through P44.13 across both installations in P44.20. The offer cannot distinguish
deletion from first use after loss of in-memory confirmation. Durable receipts,
account changes and process recovery still need a coordinated deletion policy.

Durable throttling, actual lifecycle callbacks, verification and same-edition
evidence, retention, presentation, P44.08 conditional operations, P44.21 enforcement
at dispatch, and the real module graph remain open. The fake checks profile,
consent and remote revision again before committing. A real transport must
recheck policy before dispatch and reconcile unknown outcomes.
