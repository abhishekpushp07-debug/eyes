# P35.18 · Dead consequences

This isolated JVM proposal models the flat branches and conjunctive conditions in the script compiler at `5318a2bce38e7d2a08aaed51390d89613e977155`. Supply one complete resolved season in source order or any permutation. Use unique branch ranges, resolved contexts and stable sets with each exact flag identifier present at most once per option. Collapse repeated equal terms after contradiction checks. Strip meter tokens and distinguish options on the same line with one-based ordinals.

| Warning | Locations and counting |
| --- | --- |
| IDENTICAL | Both openings, once per opposite pair in the same episode and context. Only a single literal and its inverse are exact complements in a conjunction-only grammar. |
| EMPTY | Opening and closing of a block with zero items. A note or blank item occupies a slot. |
| IMPERCEPTIBLE | Earliest setter and every reading block, once per flag. A later episode must read the flag. All reads count, including same-episode, negated and compound reads. An empty read contributes no perceptible item. |
| EVERY_OPTION | Choice and all setting options, once per shared flag. Requires at least two distinct options. Duplicate option sites and foreign-episode options invalidate the input. |

The adapter must preserve item boundaries, order, kind and semantic identities, including senders and cues. Text visibility uses the original string. A cue is perceptible even without text. Body equality compares folded text. Tests inject a small case and whitespace fold. Connect `Fold::normalize` for the real compiler. The in-memory sheet and count share one warning list and contain no body text.

## Reproduce

Use JDK 21 and point `LIB` to the local Kotlin 2.5.0 compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3. Run from this directory.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.script.compiler.DeadConsequenceTest
```

## Open checks

Fixtures are synthetic. Bind P05.14 resolved ranges and source references, reconcile every read and setter with P35.02, and verify the real six-episode count in the writer’s build-only review sheet before any ledger entry. The official JVM check is open. P25.25, approved P26.01 and Book 1 GO remain required.
