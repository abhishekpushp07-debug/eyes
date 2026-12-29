# Phones away

Run `bash proposals/book2/F/P30.05/check.sh` from the checkout root with JDK 21 and the LIB and
SERIAL paths from P30.04. The isolated check compiles P30.04 SceneRun, kernel time and IDs, the
existing AttentionMode declaration and the proposal with Kotlin 2.5.0 and JUnit 4.13.2.

## Director contract

Use the director's single writer. Call `begin` with a fresh departure ID and a preflight check of
the entire selected away span for real-time overlap. An overlap refuses entry. Capture the ID on
all callbacks. Retain the same departure across adjacent joined away spans. Never recycle an ID
on rewind. Only begin a new departure after consuming the previous return.

For reminders, deadlines and external arrivals actually due through the final beat, call `hold`
with a stable unique written position, story instant and reference. Distinguish individual banner
parts. Null is a timed skip and zero is a real option. Keep ordinary phone writes outside the
scene. A null transition refuses the update and leaves the previous save intact. Never acknowledge
an arrival until its hold commits. Identical retries coalesce at the same position.

Use `step` with the director's committed revealed prefix and resolved neighbours on the selected
route. Wait for branch resolution before using null for a boundary. Commit signals and the new
queue together against the current director save. Only Reveal advances the prefix. A counted
SceneEnds replaces P30.04's end marker. Changing to in-hand at the same place and spot instead
returns the phone without ending the joined scene.

Once returning, handle the pending head immediately, before any following thread item. Save
`delivered` with the normal handler's effects and produced notices in the same transaction.
Resume from that save after an interruption. A silent handler supplies an empty list. N denotes
an immutable ordinary notice. Following thread items still use normal focus and eligibility
rules. Pass only already accepted following notices to `finish` in their original order.

The finish callback must atomically compare the current save with the expected queue, consume
it and record the complete return once. Request one combined cue only for a successful nonempty
return. Suppress per-row cues. Restore the previous route for an empty return. On an ambiguous
write read back the authoritative record before dispatch. Never replay an already consumed return.

## Evidence and limits

The JVM fixture tests a mid-scene reminder, 100 seeded scripts, six saved cuts around five held
items, repeated arrivals, stale callbacks, a refused commit and a repeated finish. Its synthetic
handler maps references to labels. It exercises immutable in-memory saves. Production director
and VM wiring, real-time span detection, durable restore, actual phone presentation and cue
delivery, title runs and phase checks remain unverified.
