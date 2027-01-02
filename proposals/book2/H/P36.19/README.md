# Missing art and development cards

This is a synthetic test proposal for P36.19. It does not read or write a title.
Run in Bash from the checkout root with JDK 21 and LIB pointing to the existing
Kotlin 2.5.0 embeddable compiler, runtime and test jars. Set BASE to the absolute
path of the pinned compiler, model and kernel base.jar used by P36.13, SHA-256
`2fa162464b7ec19193f047db59c3be7f0643a2e7a00e0d71b02517c27e7bab4d`.

```bash
set -eu
base=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar:$BASE"
cp="$cp:$LIB/kotlinx-collections-immutable-jvm-0.5.2.jar:$LIB/tomlj-2.2.0.jar"
cp="$cp:$LIB/kotlinx-serialization-core-jvm-1.13.0.jar:$LIB/kotlinx-serialization-json-jvm-1.13.0.jar"
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 \
    -Xfriend-paths="$BASE" -classpath "$cp" -d "$out" \
    "$base/P36.19/src" "$base/P36.19/checks" "$base/P36.16/src/main" "$base/P36.22/src/main" \
    "$base/P36.13/src/main"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.titles.TareekhArtStatusTest \
    studio.script.cli.ArtStatusParityTest
```

The compiler-side test joins every reference, including repeated uses, to one
art block and one supply record per episode and asset. Supply comes from a
separate synthetic inventory. P36.03 measures files and cannot establish
absence or placeholder status alone. Supply every episode, all uses, validated
outline IDs, explicit dimensions and a depth choice. Reject duplicate records
before converting inputs to maps. One pair role per picture and the lower-case
ID subset used by intake are fixture constraints.

The Markdown projection lists missing pictures and all placeholders, including
approved ones. Approval permits only the specified episode and asset to use
a placeholder. It cannot permit an absent picture. A development card takes
the first five whitespace-delimited words. Keep all briefs and cards out of packs.
The separate checks directory compares all 128 approval subsets for seven
synthetic placeholders against P36.22 in both modes. It is a joint harness
only, to keep the compiler free of a CLI dependency. Each comparison captures
the original English script keys separately from the resolved rows and checks
every synthetic photograph with P36.13. This isolates the approval decision
without exempting visible fileless pictures from P36.22.

Real compiler inventory and release diagnostics, binding edits, approved
geometry, owner file format and scope, card rendering, report regeneration
and spoiler checks remain open. No title acceptance or release is implied.
