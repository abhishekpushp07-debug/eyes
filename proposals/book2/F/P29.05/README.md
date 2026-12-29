# Unsaved group member

P29.05 is an isolated chat draft. Pass the validated P29.03 player (ME) and the tapped unsaved PERSON or UNKNOWN to `fromGroup`. The host supplies the formatted masked number, group marker with spacing, groups in common and any revealed profile fields. Use the same resolved cast IDs for the member and thread membership.

On each Message tap, pass this messenger's declared threads and currently visible row IDs. A CHAT, SMS or UNKNOWN_NUMBER thread can open only if the member is its sole distinct peer after excluding the player. A GROUP stays a group even with one peer. Missing or ambiguous matches return one localized line. Call delegates the peer ID to the host's episode-scoped unwritten-call handler.

Synthetic JVM tests cover the same page before and after a private row appears and after rewind. P29.04 cast resolution, real row and call wiring, the episode check and both Android screenshots remain open.

## Reproduce from the repository root

Use JDK 21 and set LIB to the absolute directory of the Kotlin 2.5.0 embeddable compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3.

```bash
set -eu
src=proposals/book2/F
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" "$src/P29.03/src/main" "$src/P29.05/src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.chat.UnsavedContactTest
```
