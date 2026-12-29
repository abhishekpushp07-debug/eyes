# P27.16 · A finished recording

JVM proposal for 5318a2b. P27.11, P27.10, P21.06, P25.25, P26.01 and Book 1 GO remain prerequisites. SHOT and integration are open.

A single cursor supports both the silent player and the optional P27.19 player. A marker has no target. The host supplies resolved rows with exact message identities, a fresh Question instance per opening and a synchronous submission callback. The view attaches once to a compatible transport. A transport that reports closure also invalidates queued menus. Close the view on disposal. The serial host owns any search and evidence writes. These checks exercise requests only.

For automatic silent timing pass a nonnegative monotonic millisecond clock as `clockMs`.
Use a synchronous, non-reentrant read on the screen writer. Call `scrubber.frame()` on
display frames and `pause()` on departure. Resume explicitly with `play()`. Pausing
or seeking accounts for the time since the last frame. Reaching the written end
pauses before applying a simultaneous seek. Duplicate and older samples add no time.
An attached scrubber belongs to one view. Close on replacement and discard old controls.

Use a single time source. Without a clock, supply active deltas with `advanceBy(ms)`
as before. A supplied player owns its timing. The P27.19 muted player still needs
active deltas. The default `frame()` supplies zero elapsed time for sampling a clip.
These tests use synthetic times only. Platform lifecycle and audio wiring remain open.

Run from the archive root with a JDK and the existing nine Kotlin and JUnit jars in LIB. The fixtures directory contains standalone test doubles for recording rows and kernel IDs. Omit both in a real module.

```bash
set -eu
src=proposals/book2/D
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -Xmx384m \
  -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -Werror -cp "${cp%:}" -d "$out" "$src"/P27.{16,19}
java -XX:-UsePerfData -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.recorder.RecordingViewTest \
  studio.apps.recorder.RecordingPlaybackTest studio.apps.recorder.QueuedHurryTest
```
