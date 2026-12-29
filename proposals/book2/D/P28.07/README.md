# P28.07 · Outgoing and connected calls

Partial synthetic JVM proposal. The serial writer supplies a live selector, already revealed rows, localized labels and a single retained EndControl. Authorize only from a current performed prompt. Withdraw on replacement or fallback and detach on navigation or pause. The active call and original opening must still match at submission. Missing authority holds. The writer consumes the grant before invoking the receiver. Recreating the issuer from either save would lose that guarantee.

Use `attachWriter` for a recovered end action that advances the final active interval before
submission. Supply the identical writer selector. An equal restored view would fall behind on
that tick. ConnectedCallTest exercises rejection of that copy and one end after the tick.

P28.06 and P27.10 remain prerequisites. No durable recovery, real speech component, shell, engine append or SHOT evidence. Retain P25.25, Book 1 GO and P26.01 holds.

Run here with Bash, JDK 21 and LIB pointing to the existing Kotlin 2.5.0 and JUnit 4.13.2 jars. Engine and calls compile separately.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compile=(java -XX:TieredStopAtLevel=1 -Xmx384m -cp "${cp%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect)
"${compile[@]}" -cp "${cp%:}" -d "$out/engine" ../P28.0{4,5}/engine/src/main
"${compile[@]}" -cp "$out/engine:${cp%:}" -d "$out/calls" ../P28.0{6,7}/apps/calls/src
java -cp "$out/calls:$out/engine:${cp%:}" org.junit.runner.JUnitCore studio.apps.calls.{IncomingCallTest,ConnectedCallTest}
```
