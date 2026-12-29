# P38.08 · Captions for sounds

Place `studio/platform/a11y/CaptionPreference.kt` in :platform. The speech code and test belong to :ui:phone.
This proposal uses synthetic IDs and a fake system preference.

Supply only the writer's published `heard` decision. For a transcript opening or a bed starting, pass a strictly
increasing occurrence ID to `SoundCaptions.start` on the UI thread. Reuse it on recomposition. Insert each returned
line into its slot with secondary styling and send it once to the polite reader. Keep the rendered rows in UI state.
No notification or pin is produced.

For a queued spoken line, pass `bracket(heard)` candidates to P38.22 before queuing and sample `visible` at first
display, after any prior audio drains. P38.22 owns delivery and announcement on that path. Never submit the same
event on both paths. Zero media volume wins over an explicit off setting.

From this directory with JDK 21 and LIB pointing to the Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and
Hamcrest 1.3, run

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.SoundCaptionsTest
```

Open work includes P38.07, P27.10 and P19.11 integration, real platform settings, UI rendering, reader callbacks
and the transcript and recording SHOT checks. No title content or Android screenshots are included.
