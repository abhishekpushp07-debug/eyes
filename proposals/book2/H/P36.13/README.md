# Alternative text for visible image uses

This isolated compiler draft checks each visible occurrence in every declared language.
It removes controls, variation selectors and Hangul fillers before Unicode normalization
so a hidden mark cannot split a letter from its accent during a label check.
Blank Braille cells count as spaces.

For status, capture the current title languages and ordered visible IDs directly
from the script. Include every episode, empty lists, repeated uses and fileless
pictures. Keep this roster independent of the translations and check results.
Pass it to `AltText.checkVisible(languages, visibleIds, policies, resolve)` with
one policy per exact language tag. Each policy supplies the locale, both opening
phrases and the language's word boundary rule.

Resolve the current `Image` by episode, ID, zero-based occurrence within that
episode and ID, and language. For each occurrence the kind, decorative flag
and count of each region ID must agree across languages. Regions may appear
in any order. Resolve the place name, region labels and answered options in
that language. A missing translation has null alt. A missing
binding returns null from the resolver. Incomplete evidence returns null for the
entire check and must stop reporting in both modes. A verified season with no
visible uses returns an empty list. Otherwise each row carries its coordinates
and the release result of one fresh `check`, including successes.

For P36.22, construct a fresh `VisibleArt(languages, visibleIds, policies, resolve)`
inside the compiler for each script edition. It snapshots the roster and policies.
Its public `check()` repeats the full check and exports only occurrence keys,
language, diagnostic names and the required-text flag. The CLI calls it directly.
A stale resolver or a reduced original roster can still hide missing text.
The compiler must enumerate the bound targets independently. Comparing
translations cannot detect a target omitted in every language.
Actual script enumeration, binding lookup and CLI registration remain open.

For a direct compile, use `check` with the compile mode and reject any error.
Only missing words on an unmarked use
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

The suite includes `everyTranslationChecksTheSameRegionTargetsPerOccurrence`.
It checks reordered translations, changed target counts and IDs, and a
localized answer leak after the missing target is restored.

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
