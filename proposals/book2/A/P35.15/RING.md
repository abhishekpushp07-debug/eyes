# P35.15 · Ringing after recap

Use the trusted paused P28.21 receipt for the selected incoming occurrence. Construct one return per visit
from the original opening, numeric phone id, cycle length, full bound offer duration and confirmed active
prefix. Pass `offer.durationMs` unchanged and `record.frame.activeMs` separately. RingReturn subtracts
the prefix once. An invalid or exhausted prefix cannot request focus. A regressing display sample retires
the visit. Recover from the director's latest acknowledged pause before showing another ring.
Display the recap before requesting focus. Only the original dismissal may claim this visit.
The host keeps the selected writer and occurrence outside display saves and samples the director before each
draw. Return the committed active time only while that exact visit still owns the selection.
Call stop on departure, then recover a fresh visit from the new Paused receipt. A rejected or uncertain
transition requires reconciliation. Never infer authority or elapsed time from a restored display.

These adapters run serially without exceptions or reentry. Only the director handles gestures and timeout.
This covers a single ringing call without another simultaneous deadline, page or scene. The JVM harness uses
D's real proposals with a synthetic journal, monotonic clock and output sink. It verifies requests for a new
ring cycle and haptics. Android playback, focus callbacks, process fencing, durable storage and device proof
remain open. Keep P35.05, P15.24 and P33.04 prerequisites. No gate or ledger change.

## Reproduce

Run from this folder with JDK 21 and Bash. Set BASE to a tree containing proposals/book2 from A
81267d1da708b9aa440c80760fdf2b15dbc2f0d6 and D 62b30892358e4731bb2033ba72b38aaa8f343451.
Set RUN to a writable absolute scratch directory and LIB to the existing Kotlin 2.5.0 compiler and
test jars, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest. Production modules compile separately.
Only the cross-module test harness uses friend paths. No app or media dependency in the phone source.

```bash
set -euo pipefail
out=$(mktemp -d "${RUN:?}/ring.XXXXXXXX")
d="${BASE:?}/proposals/book2/D"
a="$BASE/proposals/book2/A/P35.15"
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
jvm=(java -XX:-UsePerfData -XX:ActiveProcessorCount=1 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx224m)
kt=("${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
"${kt[@]}" -cp "$cp" -d "$out/engine" "$d"/P28.0{4,5}/engine/src/main
"${kt[@]}" -cp "$cp" -d "$out/media" "$d"/P28.12/media/src/main
"${kt[@]}" -cp "$out/engine:$cp" -d "$out/calls" "$d"/P28.{06,07,10,21}/apps/calls/src/main
"${kt[@]}" -cp "$out/engine:$cp" -d "$out/phone" "$d"/P28.11/ui/phone/src/main "$a"/src/main ring/src/main
modules="$out/phone:$out/engine:$out/media:$out/calls"
"${kt[@]}" -cp "$modules:$cp" -Xfriend-paths="$out/phone,$out/calls,$out/media" -d "$out/tests" \
  ring/src/test "$a"/src/test "$d"/P28.11/ui/phone/src/test "$d"/P28.12/media/src/test \
  "$d"/P28.21/apps/calls/src/test
tests=("${jvm[@]}" -cp "$out/tests:$modules:$cp" org.junit.runner.JUnitCore)
"${tests[@]}" studio.ui.phone.RingReturnTest
"${tests[@]}" studio.ui.phone.{MidEpisodeReturnTest,CallLayerTest} studio.media.CallAudioTest \
  studio.apps.calls.RealInterruptionsTest
```

The prior test performed the subtraction itself. To reproduce the old caller error, use the prior A
revision in its own directory and pass the full duration to the old test's Ring constructor. After
4,301 active ms the old presenter shows 9,000 ms left instead of 4,699. On the current path run all
ten RingReturnTest cases. At 8,999 ms inject a delayed reading from the same visit, resume after three
days and verify the tone starts at zero with 1 ms left. An answer at 9,000 ms produces one timeout.
