# P27.19 · Playing a recording that has sound

JVM proposal for 5318a2b. P27.16, P27.18, P19.08, P23.01, P25.25, P26.01 and Book 1 GO remain prerequisites.

Use one serialized Selection outside both restorable copies. Build a fresh Track.finished(entries, durationMs) from validated rows and pass the same entry objects to one RecordingView. The host must independently match the asset and never regenerate authorization from a save. Pass a fresh handle per select(track, clip), with no aliasing behind handles. Keep the session bounded as it remembers handles. The current grant can be claimed once. On a rejected view binding the caller still owns the player and must close it.

Selection starts without focus. Route current focus to Selection.focus and resume explicitly after loss or hiding. Replacing or withdrawing closes the previous player or releases an unused handle. Before releasing any handle, the host pauses active playback and requires a synchronous
`VoiceClip.confirmSilence()` acknowledgement for that handle, including pending fades.
Return false for unknown or pending silence. A failed pause, confirmation or release during
retirement propagates and blocks further selection. Never retry an ambiguous operation.
A distinct unused replacement is retired separately. On mute, withdraw before switching to the silent clock. Constructing a muted player alone ignores the grant and leaves it with the host. Dispose silent players separately.

For live playback supply a director reveal callback and queue hurryAction() for the current line. Sample advanceBy on the frame clock. The clip stops at the exclusive end. The 40 ms fade is provisional. Synthetic checks assume trusted synchronous controls. Deliver visibility changes from the screen owner outside clip callbacks. Never recursively hide the screen or pause from a position getter. Repeated loss of the same focus state is safe. Real output, bus arbitration, recovery, rendering and performed stops remain open.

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
