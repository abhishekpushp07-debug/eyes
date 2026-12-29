# P35.07 · Reset patience when a new episode opens

Use `SeasonBoundary` for one selected Book 2 session, including restores. It keeps `SeasonFlow` as the only writer. At the ending lock, give `finish` the exact active checkpoint, episode key, compact result, thread history and revealed sequence numbers for that episode. The result, rows and reveal set must come from the same trusted route. The session must prevent changes to them during the call.

The first episode uses the checked roster. Later episodes start from the previous stored facts. P35.03 applies only revealed changes. Invalid or ambiguous reveals return an error before any write. The writer clears the result's patience map, keeps the other fields and commits the result and facts together. Empty maps let `World.start` use the new episode's configured patience even when the older proof rules allowed carryover.

For a verified older save between episodes, `next` and the opening callback receive a cleared copy. Historical results stay intact. Compare and replace against the exact checkpoint. An uncertain write requires reconciliation and a fresh restore. Never start automatically from a handover or an installation. Under the session writer, check the current selection, checkpoint identity, policy, availability and independent authorization before `start(observed, key)`. The host must retire stale decisions across restore, selection changes and rollback and consume each authorization once.

## Reproduce

Use Bash from P35.07 with JDK 21. Set `BASE` to the checkout root with the proposals at `39d754d830ce2623edc5bc02710138cdf7eb3e06` and engine, script and kernel declarations at `5318a2bce38e7d2a08aaed51390d89613e977155`. Set `LIB` to the existing directory of Kotlin 2.5.0 compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3.

The first compile uses the pinned constructors without serialization, read-only collection aliases and the small P35.07 World and Journal fixtures. The second uses the original P35.07 fixtures with a public EpisodeKey for its separate caller test. Keep all generated declarations out of the product.

```bash
mkdir -p build
set -euo pipefail
k="$BASE/kernel/src/main/kotlin/studio/kernel"
w="$BASE/engine/src/main/kotlin/studio/engine/world"
ir="$BASE/script/model/src/main/kotlin/studio/script/model/ir"
p="$BASE/proposals/book2/A"
f="$p/P35.07"
out="$(mktemp -d build/boundary.XXXXXXXX)"
cat > "$out/Collections.kt" <<'KT'
package kotlinx.collections.immutable
typealias PersistentList<T> = List<T>
typealias PersistentSet<T> = Set<T>
typealias PersistentMap<K, V> = Map<K, V>
fun <T> persistentListOf(vararg items: T): List<T> = items.toList()
fun <T> persistentSetOf(vararg items: T): Set<T> = items.toSet()
fun <K, V> persistentMapOf(vararg pairs: Pair<K, V>): Map<K, V> = pairs.toMap()
KT
{
  echo 'package studio.script.model.ir'
  sed -nE '/enum class (Presentation|ChoiceResult) /s/@Serializable //p' "$ir/Interaction.kt"
} > "$out/IR.kt"
{
  echo 'package studio.engine.world'
  echo 'import kotlinx.collections.immutable.*'
  echo 'import studio.kernel.*'
  echo 'import studio.script.model.ir.*'
  grep '^public enum class AttemptState ' "$w/Pending.kt"
  grep '^internal data class World(' "$f/fixture/World.kt"
  awk '/^(public|internal) data class (EpisodeKey|CardKey|PinUse|PlayerPin|PinState|Inventory|Stats|Carry|EpisodeResult|InteractionRecord|Replay)( |\()/,/^\)/ {
    if (/^public data class PinState /) print "@ConsistentCopyVisibility"
    if (/^\)/) print ")"; else if (!/@Serializable/) print
  }' "$w"/{World,Replay,Attempts}.kt
} > "$out/World.kt"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -Xmx320m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
     -Djava.io.tmpdir="$PWD/$out")
compiler=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
common=("$k"/{Ids,Outcome,Problem,SourceRef}.kt "$p"/P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt
        "$f"/fixture/Journal.kt "$f"/src/main/kotlin/studio/engine/session/SeasonFlow.kt
        "$f"/handover/src/main/kotlin/studio/engine/session/EpisodeHandover.kt)
sources=("${common[@]}" "$out"/*.kt "$p"/P35.03/src/test/kotlin/studio/engine/SeasonFactsTest.kt
         boundary/src/main/kotlin/studio/engine/session/SeasonBoundary.kt
         boundary/src/test/kotlin/studio/engine/SeasonBoundaryTest.kt)
sha256sum BOUNDARY.md "${sources[@]}" "$w"/{World,Replay,Attempts,Pending}.kt "$ir/Interaction.kt" "$f/fixture/World.kt"
"${compiler[@]}" -classpath "$cp" "${sources[@]}" -d "$out/test.jar"
"${jvm[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.engine.SeasonBoundaryTest
"${jvm[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.engine.SeasonFactsTest
sed 's/^internal data class EpisodeKey(/public data class EpisodeKey(/' "$f/fixture/World.kt" > "$out/Legacy.kt"
prior=("${common[@]}" "$out/Legacy.kt" "$f/fixture/CheckpointWriter.kt"
       "$f"/src/test/kotlin/studio/engine/SeasonFlowTest.kt
       "$f"/handover/src/test/kotlin/studio/engine/EpisodeHandoverTest.kt)
caller="$f/consumer/HandoverConsumerTest.kt"
sha256sum "${prior[@]}" "$caller"
"${compiler[@]}" -module-name engine -classpath "$cp" "${prior[@]}" -d "$out/engine.jar"
"${compiler[@]}" -module-name caller -classpath "$cp:$out/engine.jar" "$caller" -d "$out/caller.jar"
"${jvm[@]}" -cp "$out/engine.jar:$out/caller.jar:$cp" org.junit.runner.JUnitCore \
  studio.engine.SeasonFlowTest studio.engine.EpisodeHandoverTest consumer.HandoverConsumerTest
```

## Verification limits

The synthetic tests exercise 64 reveal patterns over six episodes, stale observations, retry, missing packs and lost write acknowledgements. The older process-exit test exercises its original fixture only. These tests verify inputs supplied to the opening callback. The callback is trusted to install the exact carry and facts. SeasonFlow checks only the returned episode key.

Production wiring, real roster and director evidence, compact replay validation, committed notebook pages, migration of active saves, codec and storage durability, full engine and campaign checks remain open. Keep P25.25, Book 1 GO, approved immutable P26.01 and subsequent independent and owner gates in place.
