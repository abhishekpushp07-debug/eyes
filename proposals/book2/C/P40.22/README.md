# P40.22 · Guidance for screen readers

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
  ../P40.{09/HintWords,10/HintLadder,10/HintSheet,10/HintLadderTest,13/TipsPage,20/ReturningPlayer}.kt \
  *.kt -d "$out/test.jar"
kotlin -classpath "$out/test.jar" studio.surfaces.GuidanceA11yTestKt
```

Retain one policy and reader per prompt. Call promptSpoken once from that
prompt's completion callback. Pass foreground director time to both calls.
Supply the real idle interval and current safety flags. For the single
primary skill, pass prompt.available as firstTime, prompt.returning as
returning and prompt.claim(context.stuck) as the claim. The first-use
allowance is separate. Retire both policy and prompt on replacement,
including during an announcement. A synchronous dismissal suppresses
that frame and keeps its demonstration receipt. Explicit replay can
enable a new occurrence without reviving the retired reader.
Keep the fingertip out of semantics. Post one polite line with gesture words
without moving focus. Merge each current TipsPage row with tipDescription.

Use the sheet's current line with this list of buttons. Supply accepted
hintSteps for this occurrence. Localize disclosure strength by absolute
step and total. Bind null actions as disabled. Rebuild after each receipt
or policy change. Route the revealed place button by app alone and label
it with the app name. Close the ladder when leaving the prompt.

Only neutral JVM fixtures are provided. Real reader completion, platform semantics,
focus observation, localized labels and the bound mini day remain open.
