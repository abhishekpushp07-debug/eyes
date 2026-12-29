# P35.10 · Open the signed notebook after a correction

Under one serialized selection, pass the active episode key, P35.07 Snapshot.pages in stored order,
and only the current episode's signed archive copies to SignedNotebook.corrected. For each completed
key expose a read-only function returning its P35.08 publication's read()?.pages. Bind those functions
to verified rows in the engine host. Never expose a publication, checkpoint, editor or result to the app.
Empty means verified without pages. Missing or withdrawn means withhold the notebook. Even a closed
conversation can still have the player's page. Retain no callback in the detached notebook.

The current predicate covers the entire selection, installation inventory, focus and removal gate.
Withdraw before any change, clear old rendered views, and require a fresh visit and gesture. Continue
to use SIGNED.md for search and chip handling. LongPage now receives the visit's validity while measuring.

## Reproduce

Run in P35.10 with Bash and JDK 21. Set absolute BASE to the technical sources at
5318a2bce38e7d2a08aaed51390d89613e977155 plus proposals/book2/A at
8fe5d613e7518441319afdea3d0031b00c44f9c0 and G at 445cf123d57632c783e3e7f5c97ed0d1af93415d.
Use an absolute RUN scratch path and LIB with existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2
and Hamcrest Core 1.3 jars. Reuse the reduced declarations and aliases in PAGES.md and SIGNED.md.

```bash
set -euo pipefail
src="$PWD/signed/src"
legacy="$PWD/src/test/kotlin/studio/apps/ledger/NotebookMemoryTest.kt"
sha256sum CORRECTED.md "$legacy" "$src"/main/kotlin/studio/apps/ledger/book/*.kt "$src"/test/kotlin/studio/apps/ledger/*.kt
mkdir -p "$RUN"
cd "$(mktemp -d "$RUN/ledger.XXXXXXXX")"
a="$BASE/proposals/book2/A"
ln -s "$a/P35.07/pages" pages
source <(awk '/^```bash/{p=1;next} /^sha256sum PAGES/{exit} p' "$a/P35.07/PAGES.md")
o="$out"
e="$BASE/engine/src/main/kotlin/studio/engine"
l="$BASE/apps/ledger/src/main/kotlin/studio/apps/ledger"
cp="$cp:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
sed -i '2i import studio.engine.search.*\nimport studio.engine.session.SessionState' "$o/Reader.kt"
{
  echo 'public typealias NotebookReader = Selectors.NotebookReader'
  sed -n '/^internal fun PersistentList<NotebookPage>.searchLines/,/^}/p' "$q/NotebookIndex.kt"
} >> "$o/Reader.kt"
{
  echo 'public interface NotebookReader {'
  grep -A3 '^        public suspend fun search($' "$q/Selectors.kt"
  echo '}'
} > "$o/reader.inc"
sed -i "/^public class Selectors {/r $o/reader.inc" "$o/Reader.kt"
echo 'package studio.engine.session
class SessionState' > "$o/State.kt"
source <(awk '/^sed .*androidx.compose.runtime.Immutable/{p=1} /^cp=/{exit} p' "$a/P35.10/SIGNED.md")
cat > "$o/BridgeTest.kt" <<'KT'
package studio.engine
import org.junit.Assert.*
import org.junit.Test
import studio.apps.ledger.SignedNotebookTest
import studio.apps.ledger.book.SignedNotebook
import studio.engine.session.HistoryCorrection
import studio.engine.session.HistoryRepair.*
import studio.engine.session.PageBoundary.Snapshot
import studio.engine.session.SeasonFlow.*
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.*

internal class BridgeTest {
    @Test fun closedThreadStillHasItsOriginalPageUntilInventoryChanges() {
        val fixture = SignedNotebookTest()
        val key = fixture.key.copy(episode = 2)
        val first = key.copy(episode = 1)
        val thread = ThreadId("test")
        val facts = checkNotNull(SeasonFacts.start(
            SeasonRoster(emptySet(), mapOf(thread to emptyList()), setOf(thread)),
        ).getOrNull())
        val row = Stored(first, EpisodeResult(Carry(), Stats()), facts)
        val initial = checkNotNull(Snapshot.restore(Checkpoint(1, 0, Active(first, Journal()), emptyList())) { null })
        val saved = initial.advance(Checkpoint(1, 1, null, listOf(row)), listOf(fixture.archive(1)))
        val closed = Closed(thread, "2032-01-01", "end")
        val correction = HistoryCorrection(saved, row, Edition(first, 1, "s", "v"), listOf(closed), emptyMap()) { saved }
        var inventory = HistoryCorrection.Packs(null)
        val publication = checkNotNull(correction.observe(inventory) { inventory })
        assertEquals(listOf(closed), publication.read()?.history?.threads)
        val history = mapOf(first to { publication.read()?.pages })
        fun book() = SignedNotebook.corrected(key, saved.pages, emptyList(), history) { true }
        val shown = checkNotNull(book())
        val original = checkNotNull(shown.previous())
        assertEquals(saved.pages.single().text, original.signed.text)
        assertSame(original, shown.fromChip(original, 2, 1, original.signed.id))
        shown.withdraw()
        inventory = HistoryCorrection.Packs(null)
        assertNull(book())
        assertNull(shown.fromChip(original, 2, 1, original.signed.id))
    }
}
KT
sources+=("$k/Fold.kt" "$l/page/PageLayout.kt" "$o"/{State,Notebook,LinkTest,BridgeTest}.kt
          "$e"/search/{SearchIndex,Query,Rank}.kt "$a"/P35.08/correction/src "$a"/P35.05/src
          "$a"/P35.10/src/main "$legacy" "$BASE"/proposals/book2/G/P32.12/src "$src")
sha256sum "$a/P35.07/PAGES.md" "$a/P35.10/SIGNED.md" "$w"/{World,Replay,Attempts,Pending}.kt \
    "$ir"/{Interaction,EpisodePack,Page}.kt "$q"/{NotebookReader,Selectors,NotebookIndex}.kt \
    "$f/fixture/World.kt" "$l/book/Notebook.kt"
find "${sources[@]}" -type f -name '*.kt' -print0 | sort -z | xargs -0 sha256sum
"${compiler[@]}" -classpath "$cp" "${sources[@]}" -d "$out/test.jar"
run=("${jvm[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.apps.ledger.SignedNotebookTest studio.engine.BridgeTest
"${run[@]}" studio.apps.ledger.LinkTest studio.apps.ledger.NotebookMemoryTest studio.apps.ledger.LongPageTest \
    studio.ui.phone.EpisodeOpeningTest studio.engine.HistoryCorrectionTest
```

The bridge is a scratch check joining internal fixtures. The app implementation uses only public
engine page and key types. Real host wiring, verified originals and replay, rollback and durable
storage, production modules, device and the actual six-episode checks remain open. Retain CAST-01,
LOG_ROW, level-zero 2D, chapter reviews and owner gates. No integration or ledger.
