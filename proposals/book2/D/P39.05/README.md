# P39.05 · Episode gate

Partial synthetic JVM proposal. Keep one serialized owner outside both restorable copies. Only a trusted
new handover can begin an increasing occurrence. Bind its release to that exact checkpoint and next key.
Retire on selection changes. Never reconstruct an owner or issue a new occurrence from a restored save.
Loss of authority holds. After an uncertain release reconcile the committed handover before proceeding.

Pass the adjusted eligibility deadline independently of notification quiet hours. Resume on load or tick,
or pass OpenNow for a free exit. Persist the resulting saved projection. When availability fails after
expiry or exit the wait stays cleared. Retry from that cleared projection with fresh handover checks.
Only a current, eligible selection may start. A callback attempting a start spends the occurrence first.

The digest and replay comparison uses a toy transition. Actual world hashing, replay, clock adjustment,
storage and process recovery remain open. P39.02, P09.18, P35.07 and P11.24 require integration.
Keep Book 1 GO, P25.25, approved immutable P26.01 and P35.25 GO.

Run here with Bash, JDK 21 and LIB set to the pinned Kotlin 2.5.0 and JUnit 4.13.2 jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m \
  -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -cp "${cp%:}" -d "$out" engine/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.GateControlTest
```
