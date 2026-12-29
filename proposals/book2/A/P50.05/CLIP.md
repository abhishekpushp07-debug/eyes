# P50.05 · Resuming a paused clip

Use the existing mini PAUSED_CLIP fold and incoming-call trials. For each, compare
an uninterrupted control with two returns. One gets the decoder back. The other
is refused and uses silent 2D stills. All six runs share the same synthetic clip.

Pause at frame 27. On fold, dispose the viewer and retain its route bookmark.
On a call, lose focus and background the lease. Wait one simulated minute and
deliver an old press. Require a fresh presentation after fold, no automatic
play and a new press to continue. Deliver a retired decoder fault after that
press. Check that the evidence and words stay at 27, 39 and 119 even when
the pictures come from stills 24, 48 and 96. Closing must release all charges.

## Reproduce

Run Bash in proposals/book2/A/P50.05 at 471b34d44ba8a6b98281122855f1e12e3c622f10
with this addition. Set K to proposals/book2/K at 2f4d302e85b8fbc4dc4d7488423bd50155d5f8fb
on book2/work-k. Use JDK 21. Set LIB to the existing Kotlin compiler
2.5.0 and supporting jars including Kotlin test, coroutines 1.11.0, JUnit 4.13.2
and Hamcrest Core 1.3.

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
"${j[@]}" -cp "$out/app:$cp" org.junit.runner.JUnitCore studio.app.PausedClipInterruptionTest
"${j[@]}" -cp "$cp" org.junit.runner.JUnitCore studio.media.video.DecoderLeaseTest \
    studio.media.video.ClipPolicyTest studio.apps.evidence.ClipViewerTest
```

Each module compiles separately with its own test fixtures. The probes expose
K's existing ClipFixture and ClipViewer to the app test. The clock, Surface,
AssetId, host signals and presentation acknowledgements are synthetic.
DeviceTier is extracted from P47.02. No physical decoder or Android lifecycle
is exercised. This covers only the two paused-clip interruptions above. Process
death, network loss, opening film, an actual mini, story inputs, arrivals,
route hashes, devices and release remain open. No new seed points or acceptance.

Keep P50.02, P25.05, P13.16, P14.24, P48.21, CAST-01, LOG_ROW, level-zero 2D
fallback, chapter holds, independent reviews and owner gates in force.
