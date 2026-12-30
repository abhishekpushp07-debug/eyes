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
only after the last accepted hint. Copy them before checking the occurrence
again, since even reading the list may replace it. Reject any unconfirmed
move or answer.

Use one BeginnerCounts per campaign revision. Create a BeginnerEpisode
before each synthetic episode and pass its owner to the P40.14 writer.
Retain each question before playing it. Use the returned snapshot, which
owns its candidate and ladder lists. Keep the same episode across a writer
handoff. Its commit checks the chosen run, episode and ordered visits before
reading any receipts. Never derive the expected owner or order from the log.
The callback runs on the serialized writer after the last confirmed answer.

recordEpisode copies the route, rows and nested steps before validation and
counts the same rows once per run and episode pair. Repeated written steps
keep their ordinals. Invalid rows reject the entire batch. Use shares() for
the developer report. The fixture rejects an unbound writer, a matching
peer, a partial route, reversed visits and a duplicate delivery.

The test taps each ladder request twice, checks one Search demonstration
per synthetic season and prints a top twenty. P11.05, trusted writer wiring,
P35.16 bound episodes, engine stop checks and campaign-beginner.md remain open.
