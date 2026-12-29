# P50.08 · Golden census proposal

`studio.app.audit.GoldenCensus.inspect(expected, inventory)` checks in-memory metadata and returns a Markdown table only if no findings remain. Malformed metadata or mismatched sources raise `IllegalArgumentException`. A report keeps a read-only copy of the findings.

## Synthetic example

| Module | Screens | Scenes | Goldens | Themes | Font scales | Languages | Large text | Script |
| --- | ---: | ---: | ---: | --- | --- | --- | ---: | ---: |
| alpha | 2 | 3 | 5 | DARK=2, LIGHT=3 | 100%=3, 180%=2 | en=3, hi=2 | 1/1 | 1/1 |
| beta | 1 | 1 | 2 | DARK=1, LIGHT=1 | 100%=2 | en=2 | 1/1 | 1/1 |

Scenes are distinct per screen. Theme, font percentage and language counts include every unique capture profile. Each screen needs both themes. The audit columns count new screens in each independent audit over all new screens. Membership compares module and screen name together. A large-font or translated picture alone cannot establish membership.

Supply a complete independent screen matrix, all dependent components and their latest change revisions, one row per recording, and both audit sets. Use a common ordered clock. A recording made at the change revision is current. Every earlier recording fails, even alongside a fresh variant. Repeated component records, capture IDs or profiles cannot overwrite one another.

Use one fresh `Snapshot` identity per collection, including empty audits. Pass the expected identity independently. Keep inputs stable during inspection. This catches source substitutions after tagging. The producer must ensure current, complete inputs before tagging and supply canonical module and language labels.

## Reproduce

Use JDK 21 and a local directory with Kotlin 2.5.0 embeddable compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3. Set `LIB` to that directory. From this directory run the following commands.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.app.audit.GoldenCensusTest
```

## Still open

Adapted the prior synthetic census for an isolated JVM proposal. Integration requires P50.01, P25.13, P41.06 and P42.16. Bind real inventory, component history, capture provenance and per-scene audit outputs before generating the official `docs/book2/golden-census.md`. No images, application inventory or audit execution were used. No ledger, owner approval or acceptance change.
