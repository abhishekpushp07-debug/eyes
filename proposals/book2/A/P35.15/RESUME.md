# P35.15 · Resume one paused director

Keep one serial writer for the selected path. Capture the active prompt and span at the
same sample used to pause the visit. Save the cumulative scene count and partial page
for that occurrence. Supply those frozen values and a localized line to TimedReturn.
Retain the visit during director replacement. The final dismissal alone selects a host
on the current monotonic time base. A refused selection must leave the visit paused.
Cancel on earlier focus loss and reconstruct with the returned snapshot.
Validate the same player, episode, revision, timed mode and focus before attaching. A reentrant
cancel returns null. If focus changes during attachment, refuse selection or immediately
pause the selected owner at that same sample. Retire stale closures on replacement.

During play use only the selected director for elapsed time, inputs and future pauses.
On a committed visible scene beat, advance the presenter once and pass its zero-based
offset plus one to the retained visit. The writer must validate ownership before that
commit and retire the presenter on exit. This assumes serialized, reliable beat delivery.
Ringing calls and untimed play keep their existing paths.

## Reproduce

From proposals/book2/A/P35.15 at 92eacb2ce5a07264bd36857546ad8eab456760d8 with this addition,
set C to proposals/book2/C at 26c7594419ce199e6d3e5f33ce36ab9d259895bf and TECH to the technical
root at 5318a2bce38e7d2a08aaed51390d89613e977155. Use absolute paths, Bash, Python 3, patch,
JDK 21 and LIB with the existing Kotlin 2.5.0 compiler and runtime jars, coroutines 1.11.0,
JUnit 4.13.2 and Hamcrest 1.3. The C test fixture uses its serialization-free model and
default grammar. Only the friend test module sees both internal APIs.

```bash
set -eu
out=$(mktemp -d)
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
kc=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp"
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
python3 "$C"/P33.07/prepare_stream_host.py "$TECH" "$out/tech"
"${kc[@]}" -cp "$cp" -d "$out/phone" src/main resume/src/main
"${kc[@]}" -cp "$cp" -d "$out/stream" "$out"/tech/*.kt "$C"/P33.04/*.kt \
    "$C"/P33.06/{Streams,StreamCue}.kt "$C"/P33.07/StreamBinding.kt "$C"/P33.08/{StreamSelector,TypedStream}.kt \
    "$C"/P33.09/*.kt
cp="$out/phone:$out/stream:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone,$out/stream" -d "$out/tests" src/test resume/src/test
java -cp "$out/tests:$cp" org.junit.runner.JUnitCore studio.ui.phone.{TimedReturnTest,MidEpisodeReturnTest}
java -cp "$cp" studio.engine.RealtimeRunTestKt
java -cp "$cp" studio.apps.stream.StreamPluginTestKt
```

The synthetic case retains one in-memory visit and one trusted handoff slot. It checks
a scene-hosted caption and a partial page snapshot. Actual away routing, page storage,
durable process restoration, renderer acknowledgements, P35.05 and P15.24 integration,
Android and official JVM acceptance remain open. Preserve CAST-01, LOG_ROW, level-zero
2D fallback, independent P35/P42 review and all chapter and owner holds.
