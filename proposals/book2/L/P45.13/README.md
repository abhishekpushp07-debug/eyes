# P45.13 · Payment boundary · isolated proposal

Run in Bash from the directory containing the L pockets. Set JARS to the existing Kotlin 2.5.0,
JUnit and Hamcrest jar directory and use JDK 21. Compile the two modules separately.

```bash
OUT=$(mktemp -d)
set -eu
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
compile() {
    java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror -cp "$cp" "$@"
}
compile P45.02/script/compiler/src P45.13/script/compiler/src -d "$OUT/compiler.jar"
java -cp "$OUT/compiler.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.NothingElseForSaleTest
java -cp "$OUT/compiler.jar:$cp" studio.script.compiler.AccessBindingTest
compile P45.13/build-logic/convention/src/main P45.13/fixtures -d "$OUT/boundary.jar"
java -cp "$OUT/boundary.jar:$cp" PayBoundaryTest
```

After P45.02 binding succeeds, pass the binding and all five decoded tables to
`NothingElseForSale.checkStory`. Use null for an absent table only. A decoder failure
must remain a diagnostic. The check compares whole local and store IDs against map keys
and scalar values. Reserved product fields fail even with no catalogue. Supply decoded
maps and lists before projecting away unknown fields. Expressions and aliases remain open.

The graph predicate follows P43.15 and rejects service edges from story modules.
The singular app shell hosts the coordinator. The plural apps modules run the story.
The source and API checks are synthetic heuristics. Review compiler-resolved types, nested
comments, literals and aliases before enforcement. The fixture includes JVM descriptors.

The actual callers, graph, source tree, public API dump, task registration and Gradle
positive and negative checks remain open. All upstream holds stand.
