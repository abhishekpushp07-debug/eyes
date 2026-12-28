# P28.08 · Duration-only calls

Partial synthetic JVM proposal. One retained serial issuer owns the P28.05 clock outside both restorable projections. Supply active deltas only and detach before pause. A restored view needs the original unspent grant and exact event. Withdrawal, hurry or expiry retire before any reveal. Only the receiver projects the revealed fact as ended. Reduced motion changes the display alone. Room tone is a requested state. The issuer is in memory and cannot be recreated from either save.

P28.05 and P28.07 remain prerequisites. No real content, sound, SHOT, durable recovery or Android verification. Retain P25.25, Book 1 GO and P26.01 holds.

Run here with Bash, JDK 21 and LIB pointing to the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.
```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compile=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "${cp%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect)
"${compile[@]}" -cp "${cp%:}" -d "$out/engine" ../P28.0{4,5}/engine/src/main
"${compile[@]}" -cp "$out/engine:${cp%:}" -d "$out/calls" ../P28.0{6,7,8}/apps/calls/src
java -cp "$out/calls:$out/engine:${cp%:}" org.junit.runner.JUnitCore studio.apps.calls.{IncomingCallTest,ConnectedCallTest,CallLapseTest}
```
