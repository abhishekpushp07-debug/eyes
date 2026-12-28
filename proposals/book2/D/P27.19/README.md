# P27.19 · Playing a recording that has sound

JVM proposal for 5318a2b. P27.16, P27.18, P19.08, P23.01, P25.25, P26.01 and Book 1 GO remain prerequisites.

The host supplies validated lines in reveal order from one selected recording. It checks the chosen asset and grants one Occurrence per authorized voice clip outside both restorable copies. The clip plays on the voice bus to an exclusive bound. Use the finished player as the RecordingView player, or pass a reveal callback for live playback. Sample advanceBy from the frame clock. Visibility and focus loss pause playback. Resume explicitly. Queue hurryAction() for a particular live line. Call close() on disposal.

Ownership transfers after validation only for enabled sound. A muted player leaves the grant with the host. A consumed grant cannot authorize another instance. Without a grant the cursor runs silently. The host serializes director actions. Completion guards nested finish and disposal from the clip. The clip and authority here are in memory. No claim of persistent recovery, authentication, real bus arbitration, rendering, audio output or release of a performed stop. The 40 ms fade is provisional.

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
