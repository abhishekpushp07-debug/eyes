# P50.06 · Release class names

The inventory sees the final DEX name. An R8 row such as `studio.fake.Source -> a.c:`
leaves no forbidden package in that name. P25.10 checks selected Studio names and
K P49.22 checks dev. Check both names and scan each release class directory and JAR.
A compiled `sample.dev.Probe` in a second directory must stop the check and be named.

Use this preflight in build-logic before publishing inventory. The build must supply
complete, conventionally named class roots and a matching R8 map from the same variant
and invocation. Bind both to the audited artifacts and keep the existing P25.10,
P49.22 and inventory checks. Skip indented member rows. Treat read failures as fatal.
Class entry paths are assumed to match the bytecode. This check neither decodes DEX
nor establishes mapping completeness or artifact identity.

## Reproduce

From the checkout use Bash, JDK 21 with its Java compiler and an absolute LIB containing
the existing Kotlin 2.5.0 compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3.
The tests compile neutral temporary Java probes with the installed compiler.

```bash
set -euo pipefail
P=proposals/book2/A/P50.06
OUT=$(mktemp -d)
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx384m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC
    -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$OUT")
kc=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
"${kc[@]}" -cp "$cp" -d "$OUT/test.jar" "$P/src"
for suite in studio.buildcheck.ReleaseInventoryTest studio.buildcheck.ReleaseClassesTest; do
    echo "$suite"
    "${jvm[@]}" -cp "$OUT/test.jar:$cp" org.junit.runner.JUnitCore "$suite"
done
```

Expect nine inventory checks and four class checks. This is an isolated JVM draft.
P50.01, P25.10 and P49.22 remain open. Gradle task wiring, the beta bundle, every
on-demand pack, all remaining exclusions and measured release-contents.md await evidence.
