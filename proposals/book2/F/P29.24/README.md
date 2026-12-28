# Accessible messenger actions

P29.24 is a standalone JVM draft. Use masked display text and localized words. Bind the unopened photo action to the current bubble's open handler. Expose the choices as a list and the pass action separately. The opening phrase includes the host's displayed closing time where available.

Supply the initial budget at presentation and subsequent active-time samples on the UI thread. Rebinding a live wait transfers its speech cursor and retires old actions. A zero sample closes option input. The matching timeout event and deliberate pass use the same decision. The host must consume that decision synchronously and apply the bound timeout route, including any clock advance. Option zero stays distinct.

Tests use synthetic labels and an in-memory host. The mini episode, actual timer and expiry commit, process-death recovery, Compose semantics and device screen reader remain open.

## Reproduce

Run in Bash from the repository root with JDK 21 and LIB set to the existing Kotlin 2.5.0 compiler and test jar directory.

```bash
set -eu
src=proposals/book2/F/P29.24/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.apps.chat.MessengersA11yTest
```
