# Compiler audio limits

Call AudioChecks.check before accepting an audio entry for packaging. Supply the same
immutable file measurements and sidecar snapshot as the provenance pass. Stop on
any diagnostic. Feed all note tags for that entry in minutes and two second digits.
Use an empty list only when no voice note references the asset.

Targets are per use. Set a byte cap, an exclusive true peak ceiling in dBTP and
a LUFS target for every use except peak-only cues. Voice also applies a conservative
48 kbps average including container overhead. Loudness allows half a LU either way.
The tests supply synthetic limits. Real intake table parity, codec inspection,
the intake tempo limit and compiler registration remain open.

From checkout root with existing Kotlin and JUnit jars in LIB
```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" proposals/book2/H/P38.0{3,4}/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.AudioChecksTest
```
