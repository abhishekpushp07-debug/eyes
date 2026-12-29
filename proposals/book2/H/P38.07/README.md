# P38.07 · Nothing is told by sound alone

Run this isolated compiler check once per language on resolved assets keyed by unique ID in script order.
Classify every asset containing speech as VOICE and supply its script transcript. Use the existing
transcript diagnostic at integration. The draft name AUDIO_TRANSCRIPT_MISSING is provisional.
Only development can defer a missing heard decision. Give writingBrief to the build-only writer report.
Only packHeard goes to the sound caption field, verbatim and without brackets. An atmosphere decision
needs no caption. Reject the compile on any error.

From the repository root with JDK 21 and the existing Kotlin 2.5.0 compiler, runtime, JUnit and Hamcrest jars in LIB, run

```bash
set -eu
p=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" "$p/P37.02/checks/AssetId.kt" "$p/P38.07/src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.HeardAloneTest
```

Use the kernel AssetId in the module. The stand-in supports the isolated check.
Synthetic projection checks only. P38.03, P36.13, P06.17, script and binding resolution,
brief file emission and exclusion from real serialized packs remain open. Keep all integration holds.
