# P50.06 release inventory proposal

This offline JVM example checks synthetic archive metadata against a separate build plan. It accepts one list of files per module or on-demand pack. Each file contributes its uncompressed size once. Supply file paths with slash separators, complete dotted class names for each DEX file, and resolved manifest decisions for every archive. Use an empty manifest for a pack with no declarations.

The first mismatch stops the report and identifies the affected part and item. File and class name markers cover development packages, test resources, demonstration and fixture names, common pseudo-locales and development documents. A permission requires an exact ledger entry. A component needs a resolved export decision. An exported name requires an exact match on the allowed list.

## Synthetic example

The inventory test checks this table in both input orders. The byte counts are invented.

| Delivery | Name | Files | Uncompressed bytes |
| --- | --- | ---: | ---: |
| Module | `base` | 1 | 2500 |
| Module | `player` | 2 | 12 |
| On-demand pack | `audio_02` | 2 | 3000000045 |

## Remaining work

P50.06 is open. This proposal assumes complete metadata and approved lists. It does not open archives, derive class or manifest indexes, inspect file contents or decide the production policy. Resource name checks cannot identify unmarked fixtures. Bind the actual Gradle task to the release classpath, beta bundle and every pack. Finish all remaining exclusions, verify an injected development class in a scratch build and produce the measured release document. P50.01, P25.10 and P49.22 still require separate evidence.

## Reproduce the isolated JVM check

Run in Bash from the repository root with an OpenJDK 21 runtime. Set LIB to an absolute directory containing the Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and hamcrest-core-1.3.jar. The sources target JVM 17.

```bash
set -eu
src=proposals/book2/A/P50.06/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.buildcheck.ReleaseInventoryTest
```
