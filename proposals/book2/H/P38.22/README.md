# P38.22 · Voices and screen readers

This isolated JVM draft adds a callback port to the H27 host. Construct `SpokenA11yHost(readerOn, soundOn, output)` and use it on one UI thread. Give each new presentation a strictly increasing occurrence ID. Reuse the ID for accessibility focus changes or recomposition. Send `skip(id)` on skip and `output(readerOn, soundOn)` when output settings change.

## Callback contract

Pass the eligible P38.08 descriptions in order and a complete caption, including the speaker when needed by P27.23. Render `display` visually without moving focus or announcing. Dispatch `ReadPolitely` once through the recorder or connected call's polite region. Route `PlayVoice` to the matching line on P38.13. Each `start` supplies a callback bound to that playback. A synchronous reply is safe.

| Signal | When to report | Host action |
| --- | --- | --- |
| `FINISHED` | Speech really ended | Advance after each description |
| `NOT_STARTED` | Rejection with no possible sound, including `SpokenResult.Shown` | Fall back immediately without requesting a cut |
| `CANCELLED` | Playback cancelled and confirmed silent | Fall back if still current |
| `FAILED` | Failed start or playback with uncertain silence | Cut once and wait |
| `AUDIO_FOCUS_LOST` | Recorded voice lost audio focus | Cut the voice once and wait |

A failed or cancelled voice falls back to one polite caption if the reader is enabled. A failed reader request leaves its visual text available and advances without retry. Skipped and superseded items stay retired. `cut` must silence that token and call `silent()` after cancellation or fade. Either confirmation of silence can arrive first. Late callbacks cannot stop a replacement.

Adapters must translate platform errors to signals before returning or as callbacks. A missing confirmation stalls playback to avoid overlap. The 25 synthetic tests cover policy, dispatch and callback races. Real reader completion, polite regions, focus, the player fade and Android integration with P38.08, P38.13, P27.23 and P28.23 remain open.

From this directory in Bash with JDK 21 and LIB pointing to the Kotlin 2.5.0 compiler and runtime jars plus JUnit 4.13.2 and Hamcrest 1.3, run

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.SpokenA11yTest studio.ui.phone.SpokenA11yHostTest
```
