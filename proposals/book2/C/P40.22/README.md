# P40.22 · Guidance for screen readers

Isolated JVM draft. P40.05, P40.10, P40.13 and P22.23 remain prerequisites.
Keep P25.25, owner GO, immutable P26.01 book2-start and P35.25 GO open.

From here with Bash, Kotlin 2.x and JDK 17+, set STUDIO to the checkout at
5318a2bce38e7d2a08aaed51390d89613e977155.

```sh
set -eu
out=$(mktemp -d)
k="$STUDIO/kernel/src/main/kotlin/studio"
s="$STUDIO/surfaces/src/main/kotlin/studio/surfaces"
kotlinc "$k"/{kernel/{Lexicon,Log},logging/{Log,MissingKeyLog}}.kt \
  "$s"/{card/HintSheet,tool/ToolFallback}.kt \
  "$STUDIO/script/model/src/main/kotlin/studio/script/model/LexKeys.kt" \
  ../P40.{02/Interaction,02/Skill,04/SkillBook,05/CoachMark,05/CoachPolicy,07/StuckLevel}.kt \
  ../P40.{06/FirstUsePolicy,09/HintWords,10/HintLadder,10/HintSheet,10/HintLadderTest,13/TipsPage,20/ReturningPlayer}.kt \
  *.kt -d "$out/test.jar"
kotlin -classpath "$out/test.jar" studio.surfaces.GuidanceA11yTestKt
```

Retain one `GuidanceProfiles` on the serialized host across player changes.
Only that writer calls `select(player, book)` for a committed selection,
and `clear()` before a gap with no selection. Supply a matching P40.20
player and title book. Every selection retires the previous player's
prompts across title handles via the in-memory story reset. The book,
imported knowledge and first-use history survive. A switch back to the
same objects is a new selection. Keep the old selection during ordinary
view restoration, settings and refused installs.

Capture the returned selection in callbacks. Open each occurrence with
`selection.open(Skill.of(interaction).first())` and stop on null. Never
look up a newer selection inside a delayed callback or open on a raw player.
The selection assumes the host already verified installation and owns
the active identity. No P44.08 provider or actual profile host is wired.

Bind one `selection.hints(prompt, ladder, ready, commit)` to both
`sheetFor` and `buttons`. Supply the captured selection, its prompt and
that prompt's bound ladder. Keep both callbacks on the serialized writer.
Readiness may prepare a request but must never record one. A changed
presentation or selection during preparation prevents submission. The
commit callback must check the original occurrence and ordinal and write
immediately to the captured player before any callback can switch players.
Return true only after a positive receipt. A refusal leaves the step
available for retry on the active ladder.

An ordinary exception from `ready` rejects the request. Debug logging
reports only the exception type. A new tap on either control can retry.
Never retry automatically. Cancellation, interruption and errors propagate.
The host must retire the interrupted presentation. An exception from
`commit` also propagates, since the writer may already have recorded the
step. Keep the pending gate closed, close the ladder and reconcile with
the writer. Use `resume` on a fresh ladder with its verified receipts.

A switch before acknowledgement closes the old ladder. A committed hint
stays with the original writer even when the selection has since changed.
On return supply the writer's accepted count. A new empty ladder stays
hidden on a mismatch until the host can restore the verified prefix. Never
resubmit a hint to rebuild it. Durable restoration and asynchronous writer
integration remain open. A hint alone never records a skill outcome.

Create `GuidanceA11y(reader, policy, prompt, polite)` for the initial
P40.20 presentation. Pass the same prompt to `ladder.buttons(prompt, ...)`.
For a bound P40.10 ladder the presenter must pass the original prompt
object, including after restoring a presenter. A different active prompt
gets no controls and no reads of its facts, even at the same local numbers.
The JVM test uses two separate neutral player directories and checks stale
actions after the first prompt closes. Unbound ladders retain the existing
single-presentation behaviour.
The reader uses that prompt's primary skill, its current availability and
its claim. The first-use allowance is separate. Call `promptSpoken` from
the prompt's completion callback. Supply foreground director time, the real
idle interval and current safety flags to `visible(now, context, mark, gesture)`.

For a settings visit, retain the prompt, policy and ladder. Use
`prompt.openSettings()` and `prompt.returnFromSettings(token, replay)`.
After a successful return call `readerGuide.restore(currentPoliteSink)` once
and bind fresh completion and button callbacks. If the reader setting changed,
call `restore(readerEnabled, currentPoliteSink)` instead. Enabling the reader
starts a fresh wait at speech completion. Keeping it on preserves the completed
read. Both paths retain the single announcement. Finish interrupted reads on the current
guide only. Stale speech and controls are ignored even after a synchronous
round trip. The policy's demonstration callback must belong to the retained
prompt owner. Use the current guidance on the first frame back. Off hides
the mark, while manual hint requests still follow the title's rules.

When replacing the question close the prompt, policy and ladder. On story reset call
`player.storyReset()`, on full forget call `player.forget(book)`. Use one
serialized player across title handles. A reset in the replay callback
suppresses the announcement and frame. A reset during speech suppresses
the frame but cannot recall speech already issued. Delayed buttons ignore
retired prompts. The writer must check occurrence identity before committing.
Explicit replay can enable another occurrence without reviving an old reader.
Keep the fingertip out of semantics. Post one polite line with gesture words
without moving focus. Merge each current TipsPage row with tipDescription.

Use the sheet's current line with this list of buttons. Supply accepted
hintSteps for this occurrence. Localize disclosure strength by absolute
step and total. Bind null actions as disabled. Rebuild after each receipt
or policy change. If a label callback advances the ladder through the
sheet or invalidates that page, the interrupted build returns no buttons.
Rebuild against the accepted prefix. Formatting reads one set of facts
and each published control checks live facts again when used.
For a changed option rule, pass the new effective rule to
the ladder's restore call. Keep the original prompt's first-use allowance.
Route the revealed place button by app alone and label
it with the app name. Close the ladder when leaving the prompt.
Place and Options buttons ignore nested destination taps from the same
ladder and prompt view while checking facts or opening the destination.
Two lists drawn for that pair share the guard. It releases both references
on return or failure. A later tap can retry.

A successful `ladder.restore` retires the original presenter, even when
the prompt view and labels stay the same. Bind the new ladder to both
the reader and sheet. An explicit tap on the replacement may run before
the previous callback returns. A settings return also permits fresh input
when the host keeps the same ladder. Neither operation retries an old tap.
This guard handles synchronous calls only. It cannot infer whether a
host that throws already launched an app.

The transfer regression interrupts a Place launch before it opens an
app. The host replaces the ladder without changing the view. Inside
Options readiness, a new Place tap opens app 7 once and a nested tap
from another rendering is ignored. The first callback then throws.
Its retired buttons cannot read facts or dispatch again. In both input
orders the writer receives only Options at ordinal 2. The restored Kind
and Place stay untouched. Only the assisted answer records Search.

The failure regression interrupts the fresh Place action before it opens
the app. A tap on the other control then records Options at ordinal 2.
In the lost-acknowledgement case the writer appends Options before
throwing. Even with a stale count, the second tap and transfer cannot
replay the receipt. Recovery uses all three committed steps.

The settings regression restores two verified receipts (Kind and Place)
and returns from settings inside the Place label callback. The replacement
has identical labels. The interrupted list stays hidden and delayed old
taps do nothing. Re-entry through the same button or a second list
during a fresh facts read opens each destination once. In either sheet
and reader order, only Options adds
a receipt. The separate assisted answer records Search.

The replacement regression uses synthetic LOG_ROW and Pin forms. Both
input orders share one ladder and an in-memory receipt sink. A single
explicit assisted answer records Search on the active book. Actual engine
outcome recording and atomic selection during an install remain open.
The interruption regression switches away and back before submission or
after commit in both input orders. Each path records one Kind receipt and
one explicit assisted Search outcome. The other player's book stays empty.
Only neutral JVM fixtures are provided. Real reader completion, platform semantics,
focus observation, localized labels and the bound mini day remain open.
