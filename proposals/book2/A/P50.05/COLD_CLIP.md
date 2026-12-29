# P50.05 · A fresh process reopens a paused clip

Use the existing mini PAUSED_CLIP / KILL trial. Three tests each start a writer JVM. It
plays K's synthetic sample to frame 51, pauses and syncs the viewer's route
bookmark to a temporary file. The parent waits for the saved signal, forcibly
terminates the still-open writer and waits for its exit before starting a new
reader JVM. The only saved state is the route, content revision, asset ID,
frame count, rate and last drawn frame. The reader must leave the file intact.

With the large rendition removed, reject a stale presentation of frame 0 and
a premature tap. After a simulated minute away and a second on screen there
must still be no decoder, charge, voice or screen request. On a fresh tap compare
the timeline and words at 51, 63 and 119 against uninterrupted playback. Check
decoder acquisition at 51 or silent 2D stills at 48, 72 and 96, then release all
charges. A different route, revision, asset, rate or frame count must start
covered at zero. A fourth, in-process test checks that a closed viewer
cannot overwrite a later revision even while it reports a paused state.

## Reproduce

Apply these files over proposals/book2/A/P50.05 at
dcf35ee8ab176c79344b4c4f4f901d785b99c16d and run Bash there. Set K to
proposals/book2/K at ed2e74d57bc8ef7f135823b8af94d5d589bcda72. Use JDK 21
and set LIB to the existing Kotlin compiler 2.5.0 and support jars, Kotlin
test, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest Core 1.3. The runner must
permit local child JVMs with a normal classpath and temporary storage.

```bash
set -euo pipefail
out=$(mktemp -d)
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
cp="$cp:$LIB/kotlin-test-2.5.0.jar:$LIB/kotlin-test-junit-2.5.0.jar"
j=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xmx320m -Djava.io.tmpdir="$out")
kc=("${j[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -jvm-target 17 -no-stdlib -no-reflect)
sed -n -e '/^package /p' -e '/^public enum class DeviceTier/,/^}/p' \
    "$K"/P47.02/platform/src/main/kotlin/studio/platform/device/DeviceTierProbe.kt > "$out/Tier.kt"
printf '%s\n' 'package android.view' 'class Surface' > "$out/Surface.kt"
printf '%s\n' 'package studio.kernel' '@JvmInline value class AssetId(val value: String)' > "$out/AssetId.kt"
"${kc[@]}" -cp "$cp" -d "$out/platform" "$out"/*.kt "$K"/P47.05/platform/src/main
cp="$out/platform:$cp"
"${kc[@]}" -cp "$cp" -d "$out/media" "$K"/P48.{03,04,19}/media/video/src/main \
    "$K"/P48.04/media/video/src/test "$K"/P48.19/media/video/src/test/kotlin/studio/media/video/ClipPolicyTest.kt \
    clip/media/video/src/test
cp="$out/media:$cp"
"${kc[@]}" -cp "$cp" -d "$out/evidence" "$K"/P48.11/apps/evidence/src/{main,test} clip/apps/evidence/src/test
cp="$out/evidence:$cp"
"${kc[@]}" -cp "$cp" -d "$out/app" src/test/kotlin/studio/app/InterruptionMatrix.kt clip/src/test
"${j[@]}" -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.ColdClipInterruptionTest
"${j[@]}" -cp "$cp" org.junit.runner.JUnitCore studio.media.video.DecoderLeaseTest \
    studio.media.video.ClipPolicyTest studio.apps.evidence.ClipViewerTest
```

This isolates K's viewer and playback policy with the existing test host,
synthetic clock and presentation acknowledgements, an extracted DeviceTier,
and signature doubles for AssetId and Surface. The file adapter belongs only
to this test. It exercises a completed bookmark write and a real JVM kill.
It cannot establish mid-write safety, production route persistence, Android
process recovery, a real decoder, an actual mini title or complete story
input, arrival and route-hash checks. No new seed points or formal acceptance.
Network loss, opening film, device, SHOT, signing, live, human and release
evidence remain open.

Retain P50.02, P25.05, P13.16, P14.24, P48.21, CAST-01, LOG_ROW, level-zero
2D fallback, chapter holds, independent reviews and owner gates.
