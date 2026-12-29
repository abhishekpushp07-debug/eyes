# P27.06 · The director speaks

Isolated JVM proposal for 5318a2b. From the checkpoint root, use JDK 21 and the existing pinned jars.

```bash
LIB="$PWD/lib" bash proposals/book2/D/P27.06/verify.sh
```

This adapts the inherited SpeechReveal queue. Each Line takes the resolved P27.04 SpeechProfile.
The first automatic line starts immediately. Every later automatic line takes its speaker's
answer pause. A player's line starts on tap, including at instant pace. Hurry completes the
current speech or its pause, never a pending tap. A foreign notice consumes no active time.
The pace double matches PacingMath.scale and the two PacingProfile defaults at the reference.
Only speech uses the typing multiplier. No typing event or typing duration cap applies.

Use one serialized director per take. Supply ordered, resolved beats with nondecreasing
recording offsets. Drive advanceTo with active milliseconds from zero, including tap waits
and excluding pauses of the app. The callback time measures delivery. Its payload retains
the authored or compiled recording offset across taps, fast playback and hurry. Feed the
speaker, row or text-free marker to P27.05 using the exact current take and the session's
reveal sequence. Queue commands outside the callback. On a delivery failure reconcile the
committed state before continuing. The queue will not publish the failed event twice.

Eight synthetic cases compile the P27.04 speech model and P27.05 selector with P27.16 ID
doubles. No dependency is accepted here. P09.04 and P09.05 production scheduling, VM
sequence mapping, restoration, real cast lookup, P27.03 offsets and title behavior remain
open. Retain P25.25, Book 1 owner GO, approved immutable P26.01 and later chapter holds.
No device, Android, audio or formal integration checks. No ledger change.
