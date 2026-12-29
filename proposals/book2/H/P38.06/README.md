# P38.06 · Draft spoken mark validation

In `:script:compiler`, supply decoded `[[voiced]]`, recording and voice note blocks
together. Resolve each target by kind and existing binding id. Give the pass the
script's ordered spoken line ids per complete path, including shared lines on each
path. For a voice note use sentence ids. Use a null branch for a linear path and
unique branch ids for forks. Provide measured durations for approved voice assets
only. No block leaves the target untouched. The result contains only overrides,
or the first issue with no overrides.

Place `SpokenMarks.kt` in `:script:model`. The following isolated check uses the
real kernel types and model id serializer at 5318a2bce38e7d2a08aaed51390d89613e977155.
Run from that checkout with the proposal present, JDK 21, LIB pointing to existing
Kotlin 2.5.0 compiler and runtime jars, JUnit and Hamcrest, and SERIALIZATION set
to the existing kotlinx-serialization-core-jvm-1.10.0.jar path.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar:$SERIALIZATION"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
  -classpath "$cp" -d "$out" kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt \
  script/model/src/main/kotlin/studio/script/model/IdSerializers.kt proposals/book2/H/P38.06/src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.VoicedBindingTest
```

The cases use synthetic paths, bindings and durations. The actual mini parity check,
TOML decoding, upstream script and asset resolution, pack serialization and compiler
integration remain open. Keep all chapter and integration holds.
