# Playing with sound off

Use `SilentPlay` in `:media`. Sample media volume and sound setting at dispatch
after any prior output has drained. A nonpositive volume or the sound setting
being off means silence. Pass `captionVolume` to P38.08. An effective zero
forces eligible captions even when the caption setting is off. Supply only the
writer's published sound description.

On first display of a line, supply its resolved speech-profile duration in
milliseconds. The callback requests playback once and reports whether the voice
path accepted it. For unvoiced lines return false. A returned profile gives
the duration and reveal fraction using elapsed player time. Sample the
pause-aware line clock once per frame. Use `positionMs(elapsedMs)` for exact
caption timing and `fraction(elapsedMs)` for display. The fraction reaches
one only at completion, even for an Int.MAX_VALUE duration. Position is
relative to this line. It cannot establish a day tick or audible output.
Nonpositive durations use a one-millisecond minimum. Null means follow the accepted voice
player's timing. For P38.22 use one owner for dispatch, pass `audible` as its
sound setting and cut existing output through that owner on mute. Never start
a second voice or repeat dispatch on redraw.

At cue time pass a replacement haptic only for arrivals and sample system
and user permission. Dispatch the authored tension value unchanged to visual
effects. The audio callback uses the existing P38.09 mix table only while
audible. Gate other audio starts on `audible` as well.

On opening a voice note, supply a single-line transcript hint from the lexicon.
The save owner must atomically mark it seen for the active save and return
true only on the first claim. Render only the returned text. Never ask the
player to turn on sound.

## Reproduce the JVM checks

Run from the checkout root with JDK 21 and LIB set to existing Kotlin 2.5.0
compiler and runtime jars, JUnit 4.13.2 and Hamcrest 1.3.

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
compile() {
    java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
      org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 "$@"
}
compile -Xexplicit-api=strict -classpath "$cp" -d "$out/media.jar" "$p/P38.16/src/main"
compile -classpath "$cp:$out/media.jar" -d "$out/checks.jar" \
  "$p/P38.16/src/test" "$p/P38.08/src/main" "$p/P38.16/checks"
java -cp "$out/checks.jar:$out/media.jar:$cp" org.junit.runner.JUnitCore \
  studio.media.SilentPlayTest studio.ui.phone.speech.SilentCaptionsTest
```

The UI-side check uses the P38.08 draft. Profile times, lexicon, audio
requests, effects and save claims are synthetic. Actual save persistence,
lexicon resolution, mix and player wiring, settings, vibration and device
checks remain open. Keep the integration and chapter holds.
