# Returning to an interrupted episode

P35.15 is an isolated JVM draft. Take a snapshot of the last seen notices, question and page selections, any scene in progress and the time remaining. A timed return waits for an explicit notice acknowledgement and any scene heading before starting the foreground clock. Resuming a ringing call restarts its tone without awarding fresh time.

The tests model three days away, restoration of partial work and repeated interruption. A real host must provide the foreground clock, saved state, localization, actual screens and call or scene adapters. Android behavior remains unverified.

## Reproduce the isolated JVM check

Run in Bash from the repository root with an OpenJDK 21 runtime. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/A/P35.15/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.MidEpisodeReturnTest
```
