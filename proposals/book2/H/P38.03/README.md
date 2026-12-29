# Audio manifest release check

Run AudioLedger.write with a private build directory, measured audio manifest entries
and a lookup of parsed intake fields per entry. The host binds the intended use,
positive byte count and lowercase SHA-256 to the same immutable file it will pack.
Use plain decimal seconds, LUFS and peak, and a separate input checksum. Pass null
for missing metadata. Reject duplicate keys before constructing maps. The consent
value is an opaque external reference. A person verifies the underlying permission.

Abort on any exception or null packAssets. Only the resulting ID to digest pairs
can enter the asset map. Keep the CSV, sidecars and findings local. Apply forbiddenKey
to decoded audio metadata keys. The synthetic tests cover the projection. Actual
intake schema, manifest wiring, pack emission and full spoiler scan remain open.

Run at checkout root with existing Kotlin 2.5 and JUnit 4 jars in LIB.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" proposals/book2/H/P38.03/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.AudioProvenanceTest
```
