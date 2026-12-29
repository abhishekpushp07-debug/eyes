# When to check for progress

Isolated JVM draft. Export `CODEC=/checkout/engine/src/main/kotlin/studio/engine/save/SaveCodec.kt`.
Run `JARS=/absolute/jars KERNEL=/checkout/kernel/src/main/kotlin/studio/kernel bash check.sh`
here. Use the JDK 21 and existing jars listed in P44.04 and its four kernel sources plus Versions.kt at
`5318a2bce38e7d2a08aaed51390d89613e977155`. Keep P43.09, P44.02 through P44.06 and P44.21
alongside. This isolated JVM build uses their proposal sources including Order.

Keep one Window per title and install on a serialized app writer, with the
same clock across host and client changes. A new coordinator immediately
retires the last. Suspended work holds the window until it settles. All eligibility readers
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

For an occupied remote slot with a local save, P44.06 inspects the exact offer.
The runner repeats P44.06's checked envelope extraction, using its synthetic
payload reader and omitting serialization and notice pruning. Tests script
replay, edition and order. Pass read-only replay evidence, the verified
remote edition and P44.03 order, local against remote. Missing proof or an
edition mismatch defers the decision. Quarantine and comparison callbacks
run on Dispatchers.Default. Use immutable captured inputs only. Never touch
writer-owned mutable state or live clients from these callbacks. Keep
quarantine separate from active saves. Recheck eligibility
at every suspension. Tests script the order. Revalidate reviews on the title page
before acting. Preserve both copies until a verified decision, retention and
successful atomic installation. This draft does no local writes or deletion.
It never initiates sign-in or achievement reporting.

## Upload dispatch

Supply a P44.21 OutboundGate for the same player session, title version and
client as the Selection. Retire both on a session change, including leaving
and returning to the same account. Never share a grant with another kind
of send. Keep readers synchronous and on the same serialized writer.

Use the P44.04 guarded conditional upload only. Preparation can suspend.
After preparation, the fake checks the exact offer, profile and consent
revision. The coordinator rechecks cancellation, selection, network, input,
title session and permission before the gate encloses the immediate write.
A submission callback expires on first use or return. No queue or suspension
is allowed between admission and submission. Count the admitted CloudSave
once even on a transport failure. A denial consumes no send and never
triggers an unguarded retry. The coordinator confirms a revision only when
the gate submitted and the adapter returned success. A later receipt still
belongs to the original committed revision if the host changes meanwhile.

## Open before activation

A newly empty remote can be an intentional deletion. P44.05 normally permits
upload to an empty slot. Here a previously confirmed unchanged revision stays
quiet for the same player even after a fresh lookup or renewed selection.
Keep the same Local object for the lifetime of that committed revision,
including across re-selection, profile switches and simulated cold hosts.
The Local is bound to its exact player. A late success confirms only the
original Local, even after the owner changes. Intervening observations
cannot erase confirmation.
A new committed revision is eligible at a later natural moment. Test deletion
through P44.13 across both installations in P44.20. The offer cannot distinguish
deletion from first use after loss of in-memory confirmation. Durable receipts,
account changes and process recovery still need a coordinated deletion policy.

Durable throttling, actual lifecycle callbacks, verification and same-edition
evidence, retention, presentation, P44.08 conditional operations, the
P44.21 build scan and real module graph remain open. A live adapter must
enforce the same submission boundary and reconcile unknown outcomes.
