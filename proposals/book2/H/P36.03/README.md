# Image provenance

Pass measured manifest facts and a local parsed sidecar lookup to AssetsLedger.write.
The caller must stop compilation on any fatal finding and report the path and code.
A missing development sidecar produces a warning. The CSV is build-only and reports
the measured output hash even when the declaration is stale. Keep the sidecar,
CSV and all metadata away from the pack writer. Use forbiddenKey on decoded image
object keys before accepting a pack. It does not inspect prose or raw bytes.

The field spellings are provisional until intake is agreed. Treat both hashes as SHA-256.
The TOML reader must enforce dates and reject duplicate keys. Actual manifest,
sidecar parsing and decoded pack scan wiring remain open. No title data required.

## Reproduce from the checkout with existing Kotlin and JUnit jars

```bash
set -eu
src=proposals/book2/H/P36.03/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.ProvenanceTest
```
