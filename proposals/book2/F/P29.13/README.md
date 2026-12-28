# Simulated phone decoration

P29.13 is an isolated game UI draft. A title supplies an appearance and a condition. The visual selector receives an evaluated boolean and switches the drawn keyboard label and the status indicator together. A clean app always shows the plain drawing. There is no input capture or device monitoring.

A headless JVM check draws a fictional phone surface. It compares the pixels inside and outside the two expected regions and verifies both clear when switching apps. This illustration provides no Android screenshot or title integration evidence.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/F/P29.13/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
mkdir -p "$out/shots"
java -Djava.awt.headless=true -Dwatch.shots="$out/shots" -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.WatchSkinTest studio.ui.phone.WatchSkinShotsTest
```
