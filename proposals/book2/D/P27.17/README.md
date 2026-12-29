# P27.17 · Recordings can be searched and cited

JVM proposal for 5318a2bce38e7d2a08aaed51390d89613e977155. One serialized director owns the index for the selected episode. Send only committed reveals with increasing sequence numbers. A take belongs to one opening. Close it before delivering off-record narration. On restore or replacement discard the old projection and rebuild from confirmed revealed history. Ignore late publishers, including ones for an identical thread and place.

P21 search supplies folding, filters and ranking. The story instant belongs to the item. Its recording offset is only a label. The literal message prefix and optional minute select exactly one revealed line, producing the same full folded message payload as a chat binding. Compiler uniqueness over the complete script and VM target matching still belong to their existing owners. Notification markers have no postings.

The pinned chat binder folds the whole selected text without checking for an empty fragment here. This proposal also holds any line whose full folded text is empty. The line remains visible in time searches and yields no target. Verify this extra guard with the binder owner. An empty fragment can match other messages on the same thread. This proposal does not authorize answers.

The synthetic time sample measures 100 warm, selective queries over 5,000 short rows. Actual season cost, the 10 ms acceptance check, real selector and session integration, the pack codec, mixed-source search and title checks remain open. Preserve P27.05, P21.01, P21.02, P08.10, P25.25, P26.01 and Book 1 GO.

Run here with JDK 21, LIB pointing to the existing Kotlin and JUnit jars and BASE to the pinned checkout. The two fixture files stand in for RecordingRow and Target.Message in this isolated check only. Omit both in the engine module.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -Xmx384m \
  -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -Werror -cp "${cp%:}" -d "$out" \
  "${BASE:?}/kernel/src/main/kotlin/studio/kernel"/{Ids,Outcome,Problem,SourceRef,StoryTime,Fold}.kt \
  "$BASE/engine/src/main/kotlin/studio/engine/search"/{SearchIndex,Query,Rank}.kt \
  ../P27.16/fixtures/RecordingRows.kt fixtures engine
java -XX:-UsePerfData -cp "$out:$cp" org.junit.runner.JUnitCore studio.engine.RecordingIndexTest
```

## Opening a finished search result

Pass the exact host message ID for each committed spoken row and the written length in milliseconds
on confirmed stop. Notification markers discard any supplied ID. An absent length, a length shorter
than the last offset, or missing, blank or duplicate spoken IDs leave the take searchable but hold
playback. A stop still ends the take. Later narration cannot enter it.

Resolve a hit through playback on the current index. It checks the original speech instance, then
locates its sequence in the immutable completed rows. Rebuilding the index invalidates old hits.
Use the selected row for actions. With tied offsets the P27.16 scrubber highlights the last tick,
even when the exact search result points to an earlier caption. Opening seeks while paused. The
written tail is preserved and a subsequent play from the end returns to zero.

The optional playback directory is a recorder-side JVM consumer for the existing P27.16 proposal.
Only the destination crosses modules. The synthetic producer is in the engine test file. The writer
must confirm the current selection before opening and on every request, close the old view on
departure or restore and recheck any folded answer before submission. An issued destination is a
snapshot with no revocation or submission authority. No real player, UI, SHOT, title or persistence
check ran. CAST-01, LOG_ROW, the 2D fallback and all existing holds remain unchanged.

For the combined check, run the engine block above, then run this in the same shell before exit.
These two additional tests use the earlier view and scrubber sources without friend access.

```bash
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -Xmx384m \
  -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -Werror -cp "$out:${cp%:}" -d "$out/app" ../P27.16/apps/recorder/src/main playback
java -cp "$out/app:$out:$cp" org.junit.runner.JUnitCore studio.apps.recorder.SearchPlaybackTest
```
