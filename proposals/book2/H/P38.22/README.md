# P38.22 · Voices and screen readers

Construct `SpokenA11yHost(readerOn, soundOn, output)` and use it on one UI thread. Give each new presentation a strictly increasing occurrence ID. Reuse the ID for accessibility focus changes or recomposition. Send `skip(id)` on skip and `output(readerOn, soundOn)` when output settings change.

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

## Missed callbacks

Call `host.reconcile()` on resume or after a suspected lost callback. It asks `Output.status(token)` once about the playback still holding the path, including a pending cut. The adapter can return a signal from an independent, nonblocking check. Match the exact token by identity, even across two identical descriptions of one line. Confirm silence only after queued speech and any fade have ended with no possible restart. Return `null` for uncertain or pending results. A timeout, a quiet instant or a focus event cannot confirm silence. A terminal callback that arrives during the check takes precedence over a conflicting result.

The default status is unknown. Without fresh evidence the path remains blocked. Adapters must translate platform errors to signals. The 29 synthetic tests cover policy, dispatch and recovery. Real reader completion, polite regions, focus, independent status checks, the player fade and Android integration with P38.08, P38.13, P27.23 and P28.23 remain open.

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
