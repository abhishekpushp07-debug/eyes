# P50.05 · A ring interrupted by an incoming call

Seed 5005 selects Episodes 2, 3, 4 and 6 for this pair. Each episode interrupts an open reply after
that many seconds. A focus loss stands in for the external call. The director retains one grant and
one independent audio occurrence across listener replacement. Check the exact mix sequence, silence,
saved budget, retired controls, forged authority and duplicate callbacks before a new answer.

- At 17,999 active ms the new answer connects once. Backgrounding retains the voice reservation.
  On departure a second release fails and cannot silence the replacement or change its reservation.
- At 18,000 ms the deadline wins. Deliver one missed banner. Restore two separate projections and
  inject duplicate arrival callbacks. The banner stays absent and the badge and log counts stay at one.

## Reproduce

Run Bash from P50.05 on A `e9fe5ebea8ae90805272e1ba7e61e48585010342` plus this test.
Set D to the absolute proposals/book2/D directory at `dba5812db43ef272e5338dfe46d29aa345d7746b`.
Use JDK 21. LIB points to the existing Kotlin 2.5.0 compiler and test jars, coroutines 1.11.0,
JUnit 4.13.2 and Hamcrest 1.3. The JVM test needs friend access to internal calls and phone classes.

```bash
set -eu
out=$(mktemp -d)
cp=$(printf '%s:' "${LIB:?}"/*.jar)
kc=(java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "${cp%:}"
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
"${kc[@]}" -cp "${cp%:}" -d "$out/engine" "$D"/P28.0{4,5}/engine/src
"${kc[@]}" -cp "${cp%:}" -d "$out/media" "$D"/P28.12/media/src
cp="$out/engine:${cp%:}"
"${kc[@]}" -cp "$cp" -d "$out/calls" "$D"/P28.{06,07,21}/apps/calls/src
"${kc[@]}" -cp "$cp" -d "$out/phone" "$D"/P28.{11,17}/ui/phone/src
cp="$out/phone:$out/calls:$out/media:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/calls,$out/phone" -d "$out/app" \
  src/test/kotlin/studio/app/InterruptionMatrix.kt interruption/src/test/kotlin
java -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.RingingInterruptionTest
java -cp "$cp" org.junit.runner.JUnitCore studio.engine.{CallSelectorTest,CallTimingTest} \
  studio.media.CallAudioTest studio.apps.calls.{IncomingCallTest,ConnectedCallTest,RealInterruptionsTest} \
  studio.ui.phone.{CallLayerTest,MissedCallsTest}
```

One serial JVM writer survives. The test injects selector facts after checking the submitted input.
This measures the focus, audio and notice boundaries only. Real routing, durable recovery, Android
events, player state, engine end hashes and the remaining matrix are unverified. Keep P50.02, P25.05,
P13.16, P14.24, P48.21, chapter holds, owner approval, independent review, CAST-01, LOG_ROW and 2D fallback.
