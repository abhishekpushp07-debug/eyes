# P50.09 · Comparing beta accessibility evidence

This isolated JVM proposal adapts the earlier synthetic beta comparison and invocation checks. Use `studio.app.audit.beta.compare(plan, receipts)` once for a completed collection. Failures return issues and no statement. A successful result is a synthetic Markdown example for review.

The independent plan names the beta build and packs, six ordered engine twin hashes for the same route, the complete module, scene, node and rule inventory, current suppressions and Phase 41 counts per answered question. Issue a fresh `Snapshot` for each invocation and whenever an input changes, even for identical builds. Each source must carry that identity and the exact observed artifacts. The constructor copies pack maps. The adapter must supply detached, stable lists, accurate run status and complete observations. This comparison cannot detect relabeled data or establish the truth of a cause.

Four successful runs must match every episode in sightless, no-sound, untimed and tap-only modes. Every audit row needs an outcome. A suppression must match a current violation and have a reason and a planned Book 3 or 4 phase. Scene and node counts include the module. The exception file must agree with the independent plan even when empty.

Use a stable occurrence ID within each question kind. Baselines and sightless action traces must cover the same examples exactly once. Each answered sample needs at least one action. Repeated actions count. The median averages the middle pair when the number of samples is even. Each increase requires an explanation for that sample and its exact before and after counts, including increases hidden by the median or worst case. Reasons here are short plain text. Use canonical synthetic IDs and lowercase SHA-256 digests.

The six-example fixture falls from 17 to 14 actions. Alpha improves from eight to three at worst, yet one alpha example rises from one to three. Beta rises from a median of 2.5 to 3.5 and a worst case of three to five. Both increases appear with their causes in the printed example.

## Reproduce

From this directory use JDK 21 and set `LIB` to the existing Kotlin 2.5.0 compiler and runtime JAR directory with JUnit 4.13.2 and Hamcrest Core 1.3.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.app.BetaA11yTest
```

## Open checks

P50.02, P41.17, P41.18 and P41.23 still need real inputs and checks. The P41.17 mini run and P41.18 combined mode remain separate prerequisites. Bind actual engine hashes, run assertions, trace provenance, scene inventory, approved exceptions and roadmap before updating the official statement. No app, pack, device or live run, ledger entry or acceptance.
