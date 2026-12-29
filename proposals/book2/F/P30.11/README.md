# P30.11 · Returning notices draft

Run `bash proposals/book2/F/P30.11/check.sh` at the reference root with the P30.06 settings.
For a sliced checkout set PHONE_ROOT to the pinned tree containing NotificationCenter.kt.
The harness extracts its Arrival and NoticeGroup declarations without Compose annotations.
Only the isolated queue test compiles against engine internals.

Keep one ReturnToPhone with P30.10 for the playback. Capture the previous route at departure.
Use ordinary revealed arrivals with their story instants. At P30.05 finish the writer checks the
retained interaction and atomically consumes the expected queue. Pass only its successful
result to present, including departure, notices and requestCue. A failed finish does nothing.
Use joinedInHand for PhoneReturns. Use the receipt for pick-up and indexing once.
The exit token stays private to ReturnToPhone. Silence immediately restores the prior route.

The lock overlay owns input while a stack is present. Render the individual rows in list order
using the P15.02 lock treatment and each row's time. Neither group by context nor sort by time.
Use wakeAndCue on that exact stack for one wake motion with one combined sound and haptic
request. Suppress per-item ticks, including burst ticks. A restored projection has no fresh
request. Keep its prior exit effects consumed. Send the selected conversation to ordinary
navigation and resume the existing interaction without adding director events.

The JVM checks exercise synthetic routes, stale selections, cue interruption, and a joined
P30.05 handoff in memory. Actual navigation, lock rendering, motion, cue delivery, durable
restore, Gradle and device checks remain open.
