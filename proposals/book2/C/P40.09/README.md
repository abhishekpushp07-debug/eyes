# P40.09 · Words for hints

Synthetic proposal. Run from this directory with Kotlin/JVM 2.x, JDK 17+ and STUDIO
pointing at a checkout of eyes at 5318a2bce38e7d2a08aaed51390d89613e977155.
Only the original kernel lexicon and its three logging files are required.

```sh
set -eu
src="$STUDIO/kernel/src/main/kotlin/studio"
out=$(mktemp -d)
kotlinc "$src/kernel/Lexicon.kt" "$src/kernel/Log.kt" \
  "$src/logging/MissingKeyLog.kt" "$src/logging/Log.kt" \
  HintWords.kt HintWordsTest.kt -d "$out/model.jar"
kotlin -classpath "$out/model.jar" studio.script.model.HintWordsTestKt
kotlinc -classpath "$out/model.jar" ../P40.02/Interaction.kt ../P40.02/Skill.kt \
  ../P40.08/*.kt ShapeHintWords.kt ShapeHintWordsTest.kt -d "$out/compiler.jar"
kotlin -classpath "$out/model.jar:$out/compiler.jar" studio.script.compiler.hint.ShapeHintsTestKt
kotlin -classpath "$out/model.jar:$out/compiler.jar" studio.script.compiler.hint.ShapeHintWordsTestKt
```

HintWords.kt and HintWordsTest.kt belong in the specified model paths. P40.08 declares
HintKind and PlaceRef in the compiler. ShapeHintWords.kt and its test therefore belong in
the compiler's hint package. The exhaustive mapping there keeps the model independent.
Three place types follow P40.08. A caller must resolve a surviving app and container ID
to a visible conversation, paper or pin label. A missing or blank label hides that step.
A decision has no shape to render. Kind rendering never receives a container name.

Pass title overrides to HintWords at compile time. It selects only its own entries,
rejects malformed, repeated, missing and unknown slots, and uses the kernel's literal
substitution. Only groups take {count}. Only places take {name}. A value equal to the
stock default stays in optionalKeys for the writing brief. No character lines are supplied.

P20.24 review used Lexicons.kt blob 4b3686c518d476fdbba8ac10c2cda4dd78cd9df8.
For integration the owner must add HintWords.presentation to Lexicons.presentation
before layering, report invalid overrides as source diagnostics and feed optionalKeys
to the brief. Production registration, writer copy, container lookup, story hash,
module gates and prior approvals remain open. No title or gate changes.
