# P28.21 · Call focus

Partial JVM proposal using the retained P28.06 ring and P28.07 opening match. The serial director supplies active deltas and withdraws before a call or phase changes. A newly revealed line retires the old listener and keeps the connected grant. Request fresh focus after each loss or line change. The playback port maps silence to P28.12 show(false) and a fresh start to show(true) then ring or connect on the same occurrence. A rejected start must leave silence. The director owns outgoing MoveOn.

The director may correct a rejected offer before the first grant. Validation failures spend no ring. A granted ring stays spent after withdrawal, timeout or a lost submission reply. A new visit reuses the original duration and remaining budget.

Audio callbacks must return synchronously without throwing or reentry. A null frame requests immediate silence. Only return true once silence is confirmed. A failed stop holds the entire writer, including further submissions and new calls, because playback may still be active.

`focus.advance(activeDeltaMs, Control.Message)` opens the single P28.06 reply when offered. Only the returned sheet can submit its option via `confirm(activeDeltaMs)`. Timeout wins an exact tie. Keep reporting active time while the sheet is open. Cancel dismisses the sheet at the current sample. Losing focus or going into the background retires it. Resume with the original grant and remaining time, then open a fresh sheet. A late confirmation from the old sheet spends no time. The synthetic test uses an option ID. The compiled label, caller thread and delivery still depend on P28.09 and P28.10.

The independent writer and its grants must survive both projections. A save is a display checkpoint only. Missing authority holds. No reauthorization from saves, automatic retry, durable process recovery, Android callbacks or hardware audio. The real P28.12 adapter, P23.07 and P14.20 remain open. DEV pending. Keep P25.25, Book 1 GO and P26.01 holds.

Run here with Bash, JDK 21 and LIB pointing to the pinned Kotlin 2.5.0 and JUnit 4.13.2 jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compile=(java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "${cp%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect)
"${compile[@]}" -cp "${cp%:}" -d "$out/engine" ../P28.0{4,5}/engine/src/main
"${compile[@]}" -cp "$out/engine:${cp%:}" -d "$out/calls" ../P28.0{6,7,8}/apps/calls/src apps/calls/src
java -cp "$out/calls:$out/engine:${cp%:}" org.junit.runner.JUnitCore studio.apps.calls.{IncomingCallTest,ConnectedCallTest,CallLapseTest,RealInterruptionsTest}
```
