# P27.19 · Playing a recording that has sound

JVM proposal for 5318a2b. P27.16, P27.18, P19.08, P23.01, P25.25, P26.01 and Book 1 GO remain prerequisites.

The serialized host freezes validated captions in a fresh Track per recording. Keep one Selection outside both restorable copies. Call select(track, clip) with a fresh, independently authorized voice handle. The session retains handle identities and rejects reuse even during release. The host must never alias a resource behind different handles. Only the exact track can claim the current grant once. Replacing or withdrawing it closes the prior player or releases an unused handle before return. Never regenerate grants from either copy. A muted player ignores the grant, so the host still owns it. Close silent players and views separately. The host must match the view and asset to that track.

Use the finished player as the RecordingView player or supply a director reveal callback for live lines. Queue hurryAction() for a particular line. Sample advanceBy on the frame clock, resume explicitly after focus or visibility loss and close on disposal. The clip stops at the exclusive end. The 40 ms fade is provisional.

Synthetic JVM checks include two stale copies, equal-track replacement and withdrawal during synchronous clip callbacks. Host and nonthrowing clip handles are trusted in memory. Durable recovery, real output, bus arbitration, rendering and performed stops remain open.

Run from the archive root with a JDK and existing Kotlin and JUnit jars in LIB. P27.16 fixtures stand in for row and ID types during this standalone check only.

```bash
set -eu
src=proposals/book2/D
out=$(mktemp -d)
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -Xmx512m -XX:TieredStopAtLevel=1 -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -no-stdlib -no-reflect -cp "${cp%:}" -d "$out" "$src"/P27.{16,19}
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.recorder.RecordingViewTest \
  studio.apps.recorder.RecordingPlaybackTest studio.apps.recorder.QueuedHurryTest
```
