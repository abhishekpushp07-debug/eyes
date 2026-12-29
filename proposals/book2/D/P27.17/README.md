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
