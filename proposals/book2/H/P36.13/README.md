# Alternative text for visible image uses

This isolated compiler draft reuses the earlier H validator and its ten tests.
It removes controls, variation selectors and Hangul fillers before Unicode normalization
so a hidden mark cannot split a letter from its accent during a label check.
Blank Braille cells count as spaces.

Run `AltText.check` once per language with both localized opening phrases and
that language's word boundary policy. Resolve every visible use in script order,
including repeated files, the place name and each region's answered option.
Reject a compile on any returned error. Only missing words on an unmarked use
are deferred in development. A rejected decorative mark has its own error and
still requires text. Length counts original Unicode code points up to 240.

Use `writingBrief` only in the build folder. It keeps the source descriptions
verbatim for all missing entries, including optional decorative uses. Never
substitute descriptions for alt or forward the brief or answer labels to a pack.
Call `validator.writeBrief(buildDir, result)` with that same language's result
and a trusted, private build directory per project. Open the returned offline
HTML file under alt-briefs. Each successful write replaces that language's list,
even when empty. If atomic replacement fails, discard the previous report.
The prefix and length diagnostic names remain provisional.

These synthetic checks leave compiler registration, binding and locale resolution,
brief registration and pack exclusion open. P36.03, P06.17 and P19.23 still need
integration verification. No release, title or owner approval is inferred.

## Reproduce from the proposal root with JDK 21 and existing jars in LIB

```bash
set -eu
src=proposals/book2/H/P36.13/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
compile() {
    java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
        org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 "$@"
}
compile -Xexplicit-api=strict -classpath "$cp" -d "$out/core.jar" "$src/main"
compile -Xfriend-paths="$out/core.jar" -classpath "$cp:$out/core.jar" -d "$out/test.jar" "$src/test"
java -cp "$out/test.jar:$out/core.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.AltTextTest
```
