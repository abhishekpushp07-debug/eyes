# P40.10 · Hint ladder and sheet

Run here with Kotlin/JVM 2.x, JDK 17+ and STUDIO pointing at eyes checkout
5318a2bce38e7d2a08aaed51390d89613e977155. No Android runtime is needed for this probe.

```sh
set -eu
kernel="$STUDIO/kernel/src/main/kotlin/studio"
ui="$STUDIO/surfaces/src/main/kotlin/studio/surfaces"
out=$(mktemp -d)
kotlinc "$kernel/kernel/Lexicon.kt" "$kernel/kernel/Log.kt" \
  "$kernel/logging/MissingKeyLog.kt" "$kernel/logging/Log.kt" \
  "$STUDIO/script/model/src/main/kotlin/studio/script/model/LexKeys.kt" \
  "$ui/card/HintSheet.kt" "$ui/tool/ToolFallback.kt" \
  ../P40.07/StuckLevel.kt ../P40.09/HintWords.kt *.kt -d "$out/sheet.jar"
kotlin -classpath "$out/sheet.jar" studio.surfaces.HintLadderTestKt
kotlin -J-Djava.awt.headless=true -classpath "$out/sheet.jar" studio.surfaces.HintSheetShotsTestKt
```

Keep one HintLadder on the UI thread per open interaction occurrence. Pass facts
for that question and rebuild the sheet after each accepted request or policy
change. Rendering never sends a request. Close the ladder on leaving the question.
The P20.18 request gate blocks reentrant dispatch. Each accepted tap consumes one
zero-based ordinal. A rejection leaves it available for retry. A change of option
eligibility invalidates old callbacks, including when eligibility later returns.

For the visual controls of a bound prompt use `sheetFor(prompt, { prompt.presentation },
facts, table, words, ui, send)`. Keep the ladder through settings and rebuild on
return. Both visual taps and reader actions check the current accepted count
and option eligibility before dispatch. Read `sheet.action` at activation
without caching the destination. A stale control stays inert after an
observed revocation. An accepted request that entered settings advances once.
Recheck the occurrence at the writer. Off still allows explicit requests.

For presenter replacement, pass the P40.20 prompt as the opaque prompt
argument when constructing the original ladder. Call
`restore(prompt, interaction, occurrence)` on the current ladder. Supply
the new effective rule as a fourth argument when the option policy changes.
The default keeps the previous rule, including any interaction override. Success
retires every old callback and transfers the original immutable steps and
accepted ordinal to one new ladder. A mismatched identity, a changed number
or a request still in flight leaves the owner unchanged. A bound ladder
requires this occurrence's P40.07 hintSteps to agree with its accepted prefix.
A mismatch hides the sheet and invalidates old requests. Recheck the current
option policy on every render. Revocation hides an accepted Options step.
Reinstating it restores the destination without another receipt.

Close the ladder when its prompt retires. Pass a fresh prompt on each new
player, story reset or different occurrence. Equal local numbers never grant
a transfer. An unbound ladder remains usable for a single presentation only.
The six restored prefixes exercise both written steps, kind, place and options.

The local ShapeHint represents the model values a host can expose after P40.08
filters its candidates. Pass null for a decision and omit an unresolved place.
Only P40.09 kind and place words enter the UI. A malformed count suppresses
the generated steps. A place action exposes an app ID and its label with no
container destination. The host routes Options to the existing interaction.
P21.08 keeps an unbound tool playable. Decisions follow the explicit title or
interaction policy, including Never, even when there are no bound targets.
The ordinary Level 0 decision surface remains independently reachable in the host
when the ladder link is hidden.

P08.16 currently handles written hints and a generic fallback. Real typed step
receipts, replay, accepted ordinals after process death, P40.14 deduplication and
routing to the host remain open. An engine adapter must check the occurrence and
ordinal before accepting a request. No scoring, history or progress totals appear
here. The only counter shown is how many steps remain.

The two synthetic 320 × 240 headless rasters check text bounds and visibility on
the first and last steps. Android layout, navigation, SHOT goldens, module tests
and formal gates remain unverified. The tests use stock P20.24 labels and synthetic
tokens. No title text or assets were used.
