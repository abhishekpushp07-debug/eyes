# P40.17 · Beginner policy

From here with Bash, Kotlin 2.x, JDK 17+ and STUDIO pointing at the eyes checkout
5318a2bce38e7d2a08aaed51390d89613e977155, run

```bash
set -eu
out=$(mktemp -d)
kernel="$STUDIO/kernel/src/main/kotlin/studio"
ui="$STUDIO/surfaces/src/main/kotlin/studio/surfaces"
kotlinc "$kernel"/kernel/{Rng,Hash,Lexicon,Log}.kt "$kernel"/logging/{MissingKeyLog,Log}.kt \
  "$STUDIO/script/model/src/main/kotlin/studio/script/model/LexKeys.kt" \
  "$ui/card/HintSheet.kt" "$ui/tool/ToolFallback.kt" ../P40.02/{Interaction,Skill}.kt \
  ../P40.05/CoachPolicy.kt ../P40.07/StuckLevel.kt ../P40.09/HintWords.kt \
  ../P40.10/HintLadder.kt ../P40.14/HelpStats.kt *.kt -d "$out/test.jar"
kotlin -classpath "$out/test.jar" studio.sim.BeginnerCampaignTestKt
```

Only this synthetic test combines the surface, engine and simulator drafts.
Use an episode RNG fork, stable candidate order, effective miss limit and
eligible ladder after the director wait. Keep unbound tools playable with
zero misses and Options. A decision uses a null form, empty ladder, zero
misses and zero wait. The robot chooses directly.

Serialize sends with replacement. Check occurrence identity on the writer
and in isCurrent, including after resets to equal IDs. Supply current options
only after the last accepted hint. Reject any unconfirmed move or answer.

Use one BeginnerCounts per campaign revision. For each completed episode
match the ordered route against P40.14, then call recordEpisode with the run
index and the completed receipts. Repeated written steps keep their ordinals.
Invalid rows reject the entire batch. Record each run and episode pair once.
Use shares() for the developer report.

The test taps each ladder request twice, checks one Search demonstration
per synthetic season and prints a top twenty. P11.05, trusted writer wiring,
P35.16 bound episodes, engine stop checks and campaign-beginner.md remain open.
