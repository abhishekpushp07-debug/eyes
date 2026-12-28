# Simulated phone decoration

P29.13 is an isolated game UI draft. A title supplies an appearance and a condition. The visual selector receives an evaluated boolean and switches the drawn keyboard label and the status indicator together. A clean app always shows the plain drawing. There is no input capture or device monitoring.

Keep one `WatchSurface` on the UI thread. Supply the plain system-style key label and pass the existing profile's keyboard label as `legacyLabel` to `show`. Only a missing watch table uses that legacy label. An inactive condition or a clean app uses the plain key even when the old profile label matches the watched text. Read both fields from one `frame` when preparing the decorative keys and the watch indicator. Other status indicators and keyboard visibility stay with the host.

Call `show` on every foreground entry or profile replacement. Pass a known current Boolean or wait for the first observation. Deliver ordered Boolean updates to the returned visit and call its `interrupt` on loss of foreground. An interrupted visit cannot paint again. Re-entry creates a new visit even to the same app. Late updates and disposal from earlier visits have no effect.

Headless JVM checks compare the keyboard and indicator pixels on a reused synthetic surface through app switches, interruption and return. They exercise the selector and visit lifecycle with synthetic profile data. Manifest parsing, engine selectors, Compose lifecycle and official screenshot checks remain open.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/F/P29.13/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
mkdir -p "$out/shots"
java -Djava.awt.headless=true -Dwatch.shots="$out/shots" -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.WatchSkinTest studio.ui.phone.WatchSkinShotsTest
```
