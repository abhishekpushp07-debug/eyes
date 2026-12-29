# P39.05 · Episode gate

Partial synthetic JVM proposal. Keep one serialized owner outside both restorable copies. Only a trusted
new handover can begin an increasing occurrence. Bind its release to that exact checkpoint and next key.
Retire on selection changes. Never reconstruct an owner or issue a new occurrence from a restored save.
Loss of authority holds. After an uncertain release reconcile the committed handover before proceeding.

For process recovery the handover writer must install an independent Receipt once at
the trusted boundary, keyed by a unique, increasing occurrence bound to this handover.
Pass its separately authorized ID to recover. Journal.selected returns only that selection.
Journal.replace compares the complete prior receipt and authorized selection atomically,
durably commits before returning true, and never re-enters the controller. Keep calls serialized.
Neither a save nor a notification may seed the journal. Publish the recovered saved value
to repair stale display copies before accepting gestures. A cleared gate with a missing pack
remains eligible. Null current is terminal. Reconcile failed writes against the journal,
never infer success from the display. A crash after spending can lose a reveal and requires
handover reconciliation. No automatic reissue. The JVM tests use an in-memory journal.

For a retained single-process owner use beginTimed for a new live wait with its original set time and the host-supplied pure
P39.04 CadenceMath::effectiveEnd. Plain begin accepts an already adjusted gate or no wait.
On load, tick or clock change call resume before publishing eligibility. A shorter deadline
replaces the saved gate without changing its occurrence. Publish the latest saved projection
even on Waiting. An old projection cannot issue OpenNow after a change. Notification
quiet hours never change eligibility. Resume with the current projection to wait,
or pass OpenNow for a free exit. Persist the resulting saved projection. When availability fails after
expiry or exit the wait stays cleared. Retry from that cleared projection with fresh handover checks.
Only a current, eligible selection may start. A callback attempting a start spends the occurrence first.

The digest and replay comparison uses a toy transition. Actual world hashing, replay, host clock wiring,
storage and process recovery remain open. P39.02, P09.18, P35.07 and P11.24 require integration.
Keep Book 1 GO, P25.25, approved immutable P26.01 and P35.25 GO.

Run here with Bash, JDK 21 and LIB set to the pinned Kotlin 2.5.0 and JUnit 4.13.2 jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m \
  -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -cp "${cp%:}" -d "$out" engine/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.GateControlTest
```

Recovery checks the complete selected receipt before returning Waiting, even when no
write is needed. Another handle may already have shortened or cleared this same wait.
On Held, discard stale projections and re-read the independent selection. Never restore
a longer wait from a display copy. GateControlTest includes two competing-reader cases.
