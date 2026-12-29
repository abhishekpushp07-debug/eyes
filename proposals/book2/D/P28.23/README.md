# P28.23 · Calls without sound or sight

Partial JVM proposal. From the checkpoint root use JDK 21 with the pinned Kotlin 2.5.0 and JUnit 4.13.2 jars.

```bash
LIB="$PWD/lib" bash proposals/book2/D/P28.23/verify.sh
```

## Wiring

Keep one CallsA11y on the season's serial writer outside the restorable views. Pass the retained
P28.21 host and P28.07 EndControl for the same authoritative selector. Retire the old visit on
replacement or focus loss. Reacquire focus before presenting another visit. Missing authority or
uncertain history requires reconciliation. A display save cannot recreate authority or announcements.

Present one incoming node using the resolved caller name or masked unknown label. Localize only
its available custom actions. P28.06 via P28.21 handles performed and non-message offers.
For a message use the exact P28.10 choice and visit. Route touch and reader actions through the
same node. Message opens the reply sheet, then confirmation chooses its exact text. Close the
sheet to restore the other actions. Supply active milliseconds once per tick or gesture. A tie
uses Timeout. Pass the original zero-based choice indices and timeout separately without sorting.

Use Ring for the sound and haptic cues and a full-screen 2D visual. Draw the caller and controls
at full opacity. Use highlight only on a decorative accent. It follows the same active clock at
one cycle per second and stays still under reduced motion. Muting both cues leaves this visual.
Keep the dots silent. Localize ringsLeft only on request. Count the current three-second cycle
until it finishes. Timed choices support two to six cycles. Performed rings default to 18 seconds.

As in P27.23, deliver only committed captions once in reveal order. Give caption the current
focus, stable line ID and revealed row. Resolve speaker IDs before speaking PoliteLine in a polite
live region. Keep all words verbatim. Retire focus before changing lines. Share the window returned
by attachEnd across the screen and endAction. Detach on pause or navigation. Withdraw the grant on
replacement or fallback. Deliver ended only from the P28.08 final reveal. Record announcement IDs
before synchronous delivery. Hold on ambiguous delivery.

## Recovered actions

For a recovered P28.10 reply set directReply on the original trusted P28.21 key. On a fresh
writer use `recoverReply(key, saved, journal, clock)` for a Paused receipt. An Active receipt
requires `afterDeath = true` and independent DeathJournal confirmation that this exact writer
revision and its audio stopped. Keep the original opening, zero-based indices and timeout.
Use the same ReplyJournal for focus and the immutable original and current direct-line lookups.
Never reconstruct these from either display save. For non-message offers use P28.21 recovery.

After gain call `recovered`. Keep all callbacks synchronous and non-reentrant on the serial
writer. Keep `claimArrival` outside both saves and all writer replacements. Return true for
the first recorded claim of this occurrence, false on repeat and null on uncertainty.
A new ring needs a new occurrence. The node advertises Message only for an exact current
P28.10 line, preserving caller, direct thread and wording. Without that binding the other
authorized controls and timer remain live. A new reader cannot substitute another journal.

Use only the DirectSheet returned by `perform(Message)`. Read its text on every render.
If the mapping changes, dismiss it with cancel, even when text is null. A stale sheet cannot
choose or cancel a replacement. Keep sampling the visit if a node cannot attach.
The message is a request until both committed projections agree under P28.10.

Use this one node for touch and reader actions. Each tick calls `sample()` once for the three
dots. A gesture calls `perform(control)`, `choose()` or `cancel()` once. Only P28.21 reads the
clock. Keep the host ticking while a sheet covers the controls. Querying actions, rings left,
text or pulse adds no time. Discard the sheet on cancellation, loss or replacement. Its token
cannot dismiss or confirm a subsequent reply. A deadline tie goes to Timeout.

## Recovered connected calls

Use the live P28.21 visit after gain. Keep `revealed`, `claimLine` and `waiting` synchronous and
non-reentrant on the same serial writer. Call `recoveredCaption` once for each committed line,
in reveal order. Resolve the exact caption from the authoritative key and line ID. Keep
`claimLine` outside both saves and writer replacements. Record the occurrence and stable line ID
before returning true for first delivery. Return false for a repeat or null on uncertainty.
Keep a paused line's ID on resume. Equal words at the same time may have different IDs.

Call `recoveredEnd` only for a performed CallEnd. Supply the same selector to the host and P28.07
issuer. Resolve the currently authorized grant from the independent key whenever asked. Return
null when absent or uncertain. Withdraw that grant on replacement or fallback and detach on
navigation. Share the returned action across touch and reader. Read enabled without polling the
clock. End samples once, silences the call and commits the final spent receipt before submission.
Reconcile any ambiguous result with the independent writer. Never retry a spent action.

## Scope

Twelve CallsA11yTest cases include a synthetic answer, two identical lines with distinct IDs and one
performed end. Recovered cases reject two rolled-back views, advance from 0:59 to 1:00 over
100 active milliseconds with 90 seconds away, and preserve announcements across a certified
replacement. Stale prompts, mismatched selectors and unknown history are inert. Nine BoundSemanticsTest cases use a synthetic 12-second P28.09 choice.
The recovered case pauses after eight seconds, skips 90 seconds away, then drives message 0,
decline 1, timeout 2 and answer 3 with one millisecond left. Other cases cover certified writer
replacement, stale sheets, wrong selections, missing labels and unknown arrival history.
To reproduce, run the command above. In
`recheckTheCallerAndExactWordingAfterAnnouncementAndWhileCovered` change just the thread or
trim the label after announcement. Message disappears without sampling time. Restore the line,
open Message, then change the mapping again. Text and confirmation are unavailable. Dismiss
and decline to submit only option 1. Only this harness imports compiler types. The apps remain separate and share no runtime dependency.

Original dependencies P28.06, P28.10 and P27.23 stand. Real mini-title evidence, Android semantics,
rendering, cues, durable recovery, device and integration checks remain open. Preserve P25.25,
Book 1 owner GO, approved immutable P26.01, all subsequent holds, CAST-01 and LOG_ROW.
