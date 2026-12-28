# Season facts across episodes

P35.03 is an isolated draft. The reducer uses existing kernel identifiers. A checked roster and revealed thread sequences determine which rows can change group membership, presence, names and visible threads. A failed fold leaves the previous state intact.

Nine JVM tests include an independent reconstruction at 1,200 episode boundaries across 200 seeded synthetic seasons. They exercise hidden events, ambiguous sequence numbers, roster changes and empty groups.

The real event adapter, serialization, next-world initialization, selectors, save size and title routes remain open. This directory is outside the product modules.

## Reproduce the isolated JVM check

Run in Bash from the repository root with JDK 21. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/A/P35.03/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.SeasonFactsTest
```
