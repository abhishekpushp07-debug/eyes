# P39.17 · Waiting inside an episode

Partial JVM proposal for the director. Map P39.16's bound before-line, minute and
notification line into Anchor. The engine has no compiler or services dependency.
Use a single serialized writer. Construct one AnchorWait only on an independently
authorized new occurrence at the exact selected title, episode and checkpoint.
Retain that owner, the original interval and the release decision outside both
restorable copies. A fresh Visit after selection or restore points at the same
owner. If selection or authority is uncertain, return null from current and hold.
Never derive an owner or issue another release from restored state. Reconcile any
ambiguous release with the committed checkpoint.

Call reach before the matching line enters the reveal loop. Waiting with an offer
shows only the minute. Answer Wait to create a StoryHour gate and an in-memory
record keyed to the compiled notification line, or Now to continue. Close an
unanswered offer without releasing, then resume on open. A fresh visit also
retires the old offer. Supply epoch milliseconds and zone through the clock port,
P39.04 effectiveEnd for the cap, and fresh eligibility for the continuation.
Keep clock, zone, selection, cap and eligibility callbacks side-effect-free.
Use resume on wake or clock change and pass OpenNow for a free exit. Publish the
latest gate and record after each command. Never publish a stale copy.

Assume the 30-minute grace period includes both endpoints and recheck it at
answer time. A repeated hour uses its first occurrence and a gap ends at the
transition. A deadline beyond the representable epoch range skips the offer.

Eight synthetic methods plus nine P39.05 regressions. The world digest and replay
use a toy transition. P39.05, P39.16 and P09.04 integration, durable ownership,
real pack and replay parity, P39.14 record reconciliation, delivery and device
checks remain open. Keep P25.25, Book 1 owner GO, approved immutable P26.01 and
P35.25 GO. No ledger entry or formal acceptance.

Run `bash verify.sh` here with Bash, JDK 21 and LIB pointing to the existing
pinned Kotlin 2.5.0 and JUnit 4.13.2 jars. Keep sibling P39.05 alongside.
