# P35.13 · What you did

Isolated hub proposal. Supply the current P35.06 title page instance only while this title page is visible. Give each visit, profile, revision or pack change a new instance. Return null on the phone or elsewhere. Open the exact displayed row through TitleHistory.open. Bind the selector result to the same finished row. A missing observation, changed page or foreign row discards the sheet. Dismiss it when that visit ends.

Render each row in order with its story clock, prompt in secondary style and displayed choice in primary style, including the P35.11 lexicon wording on a timeout. The empty right slot adds no child, padding, width or accessibility node. Phase 46 eligibility and approved same-row data remain separate. This draft makes no percentage lookup.

## Reproduce

Use Bash from the repository root containing P35.06, P35.11 and this proposal. The baseline is `936da2bca01a27939bce3307b82ce7e832cd9b2a`. Use JDK 21 and point LIB to the existing Kotlin 2.5.0 embeddable compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3.

```bash
set -euo pipefail
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
p=proposals/book2/A
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
compile=(java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
awk '/^package |^import studio.kernel.StoryInstant$/; /^public data class Decision\(/,/^\)/' \
  "$p/P35.11/src/main/kotlin/studio/engine/query/Decisions.kt" > "$out/Decision.kt"
"${compile[@]}" -classpath "$cp" -d "$out/engine.jar" "$out/Decision.kt" \
  kernel/src/main/kotlin/studio/kernel/{Outcome,Problem,SourceRef,StoryTime}.kt
"${compile[@]}" -classpath "$out/engine.jar:$cp" -d "$out/hub.jar" \
  "$p/P35.06/src/main/kotlin/studio/ui/hub/TitleHistory.kt" "$p/P35.13/src"
java -cp "$out/hub.jar:$out/engine.jar:$cp" org.junit.runner.JUnitCore studio.ui.hub.DecisionsSheetTest
```

The scratch builds isolate the exact public Decision declaration from engine internals. Seven synthetic tests exercise the real title history and the hub projection. The host must verify the exact selector source and retire stale views. P35.12, real route and visit binding, navigation, localization, actual rendering and zero-width measurement, official JVM and the six-row SHOT remain open. Keep the Book 1 and P26.01 gates, independent Chapter I review, CAST-01 and 2D fallback.
