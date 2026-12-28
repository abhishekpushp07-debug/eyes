# Coordinating recorded speech and a screen reader

P38.22 is a JVM draft with a fake reader. It requests a polite description before the associated line, suppresses a duplicate spoken caption during voice playback, and stops the previous playback before a replacement. Stale callbacks cannot restart a skipped line. The host must serialize commands, supply increasing occurrence IDs and report actual speech completion.

Eleven checks cover muting, failed voices, skipping, screen reader changes and reordered callbacks. Real host integration, Android live regions, audio focus and TalkBack behavior remain open.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/H/P38.22/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.SpokenA11yTest
```
