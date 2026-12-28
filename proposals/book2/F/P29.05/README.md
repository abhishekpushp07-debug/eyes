# Unsaved group member

P29.05 is an isolated chat draft. The host supplies P29.03 senders and threads keyed by the resolved cast identity, a title-formatted masked number, the group marker with spacing, common groups and any revealed profile fields. Each Message press checks the current visible thread IDs for this messenger. Only one visible direct match can open. Missing or ambiguous matches return one localized line. Call delegates the peer ID to the host's episode-scoped unwritten-call handler.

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
