# P28.14 · Unwritten calls

Partial JVM proposal. A retained episode owner projects an outgoing screen and a ringback duration for the first three attempts per contact. The title supplies localized ringing and no-answer labels and a P28.05 profile of two to six three-second cycles. Missing or invalid input holds. Later attempts show the answer immediately. Each accepted attempt, including an immediate answer, adds one muted row to the newest-first episode view. It never enters the selector, contributes to a missed badge or issues a story action.

The serial host must publish every current selector and interaction transition through `refresh` before dispatch or display. Unknown authority holds. Route a matching waiting call to its existing performed owner. Forward only fresh requests for eligible contacts, as in the P28.13 contact page test. A blocking interaction, active call, recording or overlapping attempt returns `Shake`. The host provides the tactile effect.

Play the loop for the current frame only. Stop on replacement, withdrawal, pause or retirement. Deliver absolute active elapsed time for that same frame, then acknowledge the displayed message to close it. Retire on episode exit. Never reconstruct the owner, quota or callback authority from a restored screen. The host owns lifecycle, preemption and actual audio.

The test checks real proposal selector rows, state and faults around a synthetic page request. P10.11 journal length, world hash and thread equality still require the actual engine. P28.07, P28.13 and P10.11 remain prerequisites. No durable restoration, UI wiring, device, audio or formal acceptance evidence. Retain P25.25, Book 1 GO and approved immutable P26.01 holds.

Run here with Bash, JDK 21 and LIB pointing at the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compile=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "${cp%:}" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect)
"${compile[@]}" -cp "${cp%:}" -d "$out/engine" ../P28.0{4,5}/engine/src/main
"${compile[@]}" -cp "$out/engine:${cp%:}" -d "$out/calls" ../P28.{06,07,13}/apps/calls/src/main apps/calls/src
java -XX:-UsePerfData -cp "$out/calls:$out/engine:${cp%:}" org.junit.runner.JUnitCore studio.apps.calls.UnwrittenCallTest
```
