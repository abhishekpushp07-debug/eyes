# P45.13 · Payment boundary · isolated proposal

Run from the directory containing P45.13 with the local Kotlin distribution at `KC`.
The one-off test jar combines otherwise separate compiler and build-logic fixtures.

```sh
mkdir -p build/l1
"$KC/bin/kotlinc" $(find P45.13 -name '*.kt') -d build/l1/checks.jar &&
java -cp "build/l1/checks.jar:$KC/lib/kotlin-stdlib.jar" studio.script.compiler.NothingElseForSaleTest &&
java -cp "build/l1/checks.jar:$KC/lib/kotlin-stdlib.jar" PayBoundaryTest
```

Call the compiler predicate on the five decoded story tables with the set of all local and store product IDs.
It compares whole scalar references and product keys. It cannot resolve expressions or aliases in source data.
The graph predicate follows P43.15 and rejects service edges from the story modules. The singular app shell hosts
the coordinator. The plural apps modules run the story. The source and API scans are preliminary heuristics.
Use dotted names for package checks. Review compiler-resolved types, aliases and comments before enforcement.

The synthetic tests exercise predicates only. The actual table callers, module graph, source tree, public API
dump, task registration and Gradle positive and negative checks remain open. All upstream holds stand.
