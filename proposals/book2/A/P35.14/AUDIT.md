# P35.14 · Keep route diagnostics out of the release

The support tool exposes spoilers. Keep it on the developer machine. This JVM audit checks the two known owners, `studio.engine.query.RouteReport` and `studio.script.cli.SaveRoute`, including nested classes and Kotlin file facades. It reads `this_class` from JVM bytecode and follows DEX class definitions through type and string indexes. A class reference or a similar name alone does not establish a definition.

Use two checks on the same trusted release build. First scan **every unshrunk release input JAR** before R8. Supply class directories as JARs and expand nested archives separately. Then scan the built APK and AAB with the **complete R8 mapping from that build**. The audit checks original class names and qualified member owners in the mapping. It scans each packaged DEX, including secondary files and bundle modules. Any rejected input stops the command.

One mapped Studio class found in each Android archive establishes only partial overlap. A stale or incomplete mapping may still overlap. Inlining, merging or relocation can hide code. Neither the mapping nor the packaged scan replaces the unshrunk check. Have the trusted producer bind the entire input set, mapping, APK and AAB to the same variant and build. Preserve the existing `releaseAudit` checks, including its artifact identities before and after inspection.

## Reproduce the synthetic checks

Use Bash in `proposals/book2/A/P35.14` with JDK 21. Keep the original `src` proposal at `39d754d830ce2623edc5bc02710138cdf7eb3e06`. Set `LIB` to the absolute directory with Kotlin 2.5.0 compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3. Compile to one JAR so the test can enumerate the developer classes.

```bash
set -euo pipefail
mkdir -p build
out=$(mktemp -d build/audit.XXXXXXXX)
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$cp" src audit/src -d "$out/test.jar"
java -Djava.io.tmpdir="$PWD/$out" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore \
  studio.buildcheck.RouteClassAuditTest studio.engine.query.RouteReportTest
```

The negative controls use all 19 real JVM class files emitted by the two proposal sources, one at a time. Android controls use synthetic DEX indexes, dummy manifests and synthetic mapping rows. No player export, release build or signed package was used.

## Later release check

Run the following from the same shell only with trusted build outputs. Set `releaseJars` to the complete Bash array of unshrunk class JAR paths and set `MAPPING`, `APK` and `AAB` to that build's files. Keep the test JAR out of the app.

```bash
audit=(java -cp "$out/test.jar:$cp" studio.buildcheck.RouteClassAuditKt)
"${audit[@]}" "${releaseJars[@]}"
"${audit[@]}" --mapping "$MAPPING" "$APK" "$AAB"
```

Inputs must be standard ZIP archives with at least one class each. Supported DEX versions are 035 and 037 through 040 with a single little-endian header. Code entries are limited to 16 MiB per JVM class and 128 MiB per DEX file. The scanner reads declaration indexes. It does not verify complete bytecode, signatures, manifest contents, nested payloads or the authenticity and coverage of supplied artifacts.

Keep P35.02, P35.11 and P10.17, export decoding and trusted route replay, CLI dispatch, Gradle wiring, actual release inspection and independent acceptance open. Preserve Book 1 GO, P25.25, approved immutable P26.01, chapter and owner holds, CAST-01, LOG_ROW and the 2D fallback.
