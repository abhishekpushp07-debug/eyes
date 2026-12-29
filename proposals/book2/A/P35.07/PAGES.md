# P35.07 · Keep the page the player signed

Use one PageBoundary per selected Book 2 session. Its SeasonBoundary delegates to the same SeasonFlow writer.
Under the ending lock, supply the active checkpoint, compact result and matching evidence. The writer replaces
the prior snapshot with one containing both the signed pages and the checkpoint. A rejected projection keeps
the journal intact. If replacement throws, reconcile the outcome before restoring. A handover never starts play.
Before explicit start the host must check the selection, current occurrence outside rollback copies, authorization
and policy. Use each authorization once.

For a checked legacy checkpoint, supply evidence for each original result. Restore returns null for an unresolved
original. An empty list requires a verified route with no committed pages. Pages are newest episode and page first.
Use the complete episode key and local page number. Only signed words enter the returned bank. Corrections can
change the P35.08 conversation or leave a closed stub. They cannot supply an alternative original page.

The trusted host must independently establish the original content hash, committed page numbers and replay from
the exact seed, input codes, prior carry and installed edition. Never infer these from a corrected edition.
World.finish can lack replay metadata. The adapter must verify actual consumption and journal identity even then.
Keep the terminal world and evidence immutable throughout. Retain the original history separately at the ending
write where needed. The page snapshot alone cannot establish input order, restore compatibility or safe pruning.

## Reproduce

Run Bash from P35.07 with JDK 21. Set BASE to the repository root with the A proposals at
da5e836a6de4a1f942a1a4a6bec6941dd3f1afd7 and engine, kernel and script at
5318a2bce38e7d2a08aaed51390d89613e977155. Set LIB to the existing Kotlin 2.5.0 compiler and runtime,
JUnit 4.13.2 and Hamcrest Core 1.3 jar directory. This isolated check uses the P35.07 fixtures with the
terminal fields added, read-only collection aliases, reduced pack declarations and extracted notebook code.
Serialization, unrelated model fields and the enclosing selectors constructor are omitted.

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
  echo 'import studio.kernel.*'
  sed -nE '/enum class (Presentation|ChoiceResult) /s/@Serializable //p' "$ir/Interaction.kt"
} > "$out/IR.kt"
{
  echo 'package studio.engine.world'
  echo 'import kotlinx.collections.immutable.*'
  echo 'import studio.kernel.*'
  echo 'import studio.script.model.ir.*'
  grep '^public enum class AttemptState ' "$w/Pending.kt"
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
q="$BASE/engine/src/main/kotlin/studio/engine/query"
cat >> "$out/Collections.kt" <<'KT'
fun <T> Iterable<T>.toPersistentList(): List<T> = buildList { addAll(this@toPersistentList) }
KT
{
  grep '^public enum class Status ' "$w/World.kt"
  sed -n '/^internal data class PageResult(/,/^}/p' "$w/World.kt"
  sed -n '/^internal data class World(/s/)$/,/p' "$f/fixture/World.kt"
  sed -nE '/^    (internal )?val (pages|status|result):/p' "$w/World.kt"
  echo ')'
} >> "$out/World.kt"
{
  sed -n '/^public sealed interface PagePart/,/^}/p; /^public data class PageDef/,/^}/p' "$ir/Page.kt" |
    sed '/@Serial/d; /data class PageDef/i @ConsistentCopyVisibility'
  echo 'private fun <T> Collection<T>.frozenList(): List<T> = buildList { addAll(this@frozenList) }'
  sed -n '/^public data class PackHeader(/,/^) {/p' "$ir/EpisodePack.kt" |
    grep -E '^public|^    val (title|season|episode|name|date|logline|contentHash):'
  echo ')'
  echo 'public class Op'
  echo 'public class EpisodePack('
  sed -nE '/^    val (header: PackHeader|ops: List<Op>|pages: List<PageDef>)/p' "$ir/EpisodePack.kt"
  echo ')'
} >> "$out/IR.kt"
{
  echo 'package studio.engine.query'
  echo 'import kotlinx.collections.immutable.*'
  echo 'import studio.engine.world.*'
  echo 'import studio.kernel.*'
  echo 'import studio.script.model.ir.*'
  sed -n '/^internal class PageLocation(/,/^)/p; /^public typealias NotebookPage /p' "$q/NotebookReader.kt"
  echo 'public class Selectors {'
  sed -n '/^    public class NotebookPage /,/^    }/p' "$q/Selectors.kt"
  echo '}'
  sed -n '/^internal fun NotebookPage.signedText()/,/^}/p; /^private const val FIRST /p' "$q/NotebookIndex.kt"
  sed -n '/^private fun PageDef.visibleLines()/,/^$/p; /^internal fun EpisodePack.signedPage(/,/^}/p' "$q/NotebookReader.kt"
} > "$out/Reader.kt"
sources=("${common[@]}" "$out"/*.kt "$k/StoryTime.kt" "$p"/P35.03/src/test/kotlin/studio/engine/SeasonFactsTest.kt
         "$f"/boundary/src/main/kotlin/studio/engine/session/SeasonBoundary.kt
         "$f"/boundary/src/test/kotlin/studio/engine/SeasonBoundaryTest.kt
         "$p"/P35.08/src/main/kotlin/studio/engine/session/HistoryRepair.kt
         pages/src/main/kotlin/studio/engine/session/PageBoundary.kt
         pages/src/test/kotlin/studio/engine/PageBoundaryTest.kt)
sha256sum PAGES.md "${sources[@]}" "$w"/{World,Replay,Attempts,Pending}.kt "$ir"/{Interaction,EpisodePack,Page}.kt \
  "$q"/{NotebookReader,Selectors,NotebookIndex}.kt "$f/fixture/World.kt"
"${compiler[@]}" -classpath "$cp" "${sources[@]}" -d "$out/test.jar"
echo 'New'
"${jvm[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.engine.PageBoundaryTest
echo 'Regression'
"${jvm[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.engine.SeasonBoundaryTest studio.engine.SeasonFactsTest
```

## Limits

Synthetic JVM checks cover the callback boundary. Production replay, storage codec, durability, migration,
save budgets, UI and device checks remain open. Keep the chapter reviews, P25.25, owner GO and approved
immutable P26.01 in place. No integration or acceptance follows from this draft.
