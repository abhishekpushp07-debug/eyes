# First visible thread activity

P29.06 is an isolated reducer. A fresh arrival is emitted separately from settled thread rows. Private messages resolve to the destination thread, with a notice anchored at the reveal. Rebuilding earlier history preserves the original birth and latest activity without issuing old arrivals again.

Use only the revealed prefix from the director and commit the next state before delivering an emission. Synthetic fixtures exercise ordered and grouped histories. The real event adapter, episode route and notice UI are still open.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar, hamcrest-core-1.3.jar, kotlin-test-2.5.0.jar and kotlin-test-junit-2.5.0.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/F/P29.06/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar:$LIB/kotlin-test-2.5.0.jar:$LIB/kotlin-test-junit-2.5.0.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.ThreadBirthTest
```
