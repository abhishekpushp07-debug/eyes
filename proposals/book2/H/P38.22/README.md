# P38.22 · Voices and screen readers

This isolated JVM draft extends the H26 policy. Use one host on the UI thread and unique increasing occurrence IDs. The host serializes callbacks, replaces queued work and waits for confirmed silence before another playback. A display changes only the visual caption. The adapter must report actual speech end or confirmed cancellation with the original token, even after a failed voice start. A missing callback stalls playback.

The synthetic tests cover policy and dispatch. Real reader completion, polite live regions, audio focus, the player fade and Android integration with P38.08, P38.13, P27.23 and P28.23 remain open.

From this directory in Bash with JDK 21 and LIB pointing to the Kotlin 2.5.0 compiler and runtime jars plus JUnit 4.13.2 and Hamcrest 1.3, run

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.SpokenA11yTest studio.ui.phone.SpokenA11yHostTest
```
