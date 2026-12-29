# Audio manifest release check

Call AudioLedger.writeStaged with a private build folder, the frozen P38.02 staging
root, measured manifest assets and operator declarations keyed by asset id. For v1
the reader expects v1/sidecar.json from intake.py, ASCII json.dumps defaults up to
64 KiB. Supply the use, size and lowercase SHA-256 measured independently on the
same immutable v1/v1.ogg that will be packed. Keep one writer and freeze the root
through packaging. Supply a recorded voice consent reference or synthetic voice
tool, model and explicit imitation statement tied to the output digest. Never put
these in the intake file. A person verifies the underlying permission.

Abort on any exception or null packAssets. Only the resulting ID to digest pairs
can enter the asset map. Keep the CSV, sidecars and findings local. Apply forbiddenKey
to decoded audio metadata keys. The synthetic tests cover the projection. Production
manifest wiring, pack emission and full spoiler scan remain open.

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
