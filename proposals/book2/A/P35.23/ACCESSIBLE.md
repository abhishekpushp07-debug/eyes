# P35.23 · Timed return with a screen reader

Use a single AccessibleTimedReturn for the selected paused, timed, non-ringing visit.
Retain it across recomposition. It owns P35.15 TimedReturn. Keep the original
MemoryA11y.Return for ringing and untimed visits. Supply localized labels and look
up only the saved heading. Render the current screen. Deliver each takeSpeech result
in order and call finish with that exact object. Interrupted speech may be requested
again. Only a completed reading exposes a Continue action. Bind its exact button.
Only a player press on the final step can select a director. A failed selection
requires a new reading and press.

Serialize all calls on the UI writer. Before replacing a paused visit, call cancel,
discard pending speech and buttons, and retain the returned snapshot. As in P35.15,
selection is synchronous. A reentrant cancel returns null. Check ownership, revision,
timing mode and focus at attachment. Refuse a stale selection before mutating the
director. If focus changes at commit, pause the selected host at that same sample.
Once playing, the host owns pause, elapsed time and inputs. Advance revealNext once
per committed scene beat. Retire the view on exit.

## Reproduce

From proposals/book2/A/P35.23 at b24252d9a90a93f8392a4b1e59ec37f0d2cc04ed with these
additions, set C to proposals/book2/C at 26c7594419ce199e6d3e5f33ce36ab9d259895bf
and LIB to the existing compiler and runtime jars. Use absolute paths, JDK 21,
Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest 1.3. Only tests see the internal hub API.

```bash
set -euo pipefail
out=$(mktemp -d)
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
kc=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp"
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
"${kc[@]}" -cp "$cp" -d "$out/phone" ../P35.05/src/main ../P35.15/{src,resume/src}/main src/main timed/src/main
"${kc[@]}" -cp "$cp" -d "$out/director" "$C/P33.04/RealtimeRun.kt"
"${kc[@]}" -cp "$cp" -d "$out/hub" ../P35.06/src/main
cp="$out/phone:$out/director:$out/hub:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone,$out/hub" -d "$out/tests" \
  ../P35.05/src/test ../P35.15/src/test src/test timed/src/test
java -cp "$out/tests:$cp" org.junit.runner.JUnitCore studio.ui.phone.AccessibleTimedReturnTest
java -cp "$out/tests:$cp" org.junit.runner.JUnitCore studio.ui.phone.{MemoryA11yTest,EpisodeOpeningTest,MidEpisodeReturnTest}
```

Synthetic JVM inputs, fake speech and the C draft director only. The opening
regression exercises the P35.05 presenter. P35.13 stays on the title page.
Real mini and P15.19 semantics, sheet integration, assistive technology, actual
lifecycle and storage, and official checks remain open. Preserve CAST-01, LOG_ROW,
2D fallback, independent P35/P42 review and all chapter and owner holds.
