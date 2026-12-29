# P35.10 · Read a committed page

Bind one SignedNotebook to one authorized selection and publication. Pass its EpisodeKey and verified original
P35.07 archive pages plus any current signed archive copies. Missing originals mean null. A verified day without
a page contributes no row. The address uses title and season slugs, episode and zero-based page number.
The archive bank must equal the signed words. No editor or unselected choices enter the view.

Keep the exact previous page handle with P35.05 and pass its episode and signed.id through PageKey. On a fresh
press use the accepted target and that handle in fromChip. Use back with the same visit. Suppress the chip
on ambiguity unless the host knows the precise page number. Read layout boxes with the corresponding words.
In a focused notebook call find with a current publication check including removal status. Search ranks lines
and handwriting, checks the complete archive again and adds literal or folded matches. Withdraw and clear views
before replacement, removal, loss of focus or deletion. Require fresh selection after exact terminal receipt.

## Reproduce

Run Bash in P35.10 with JDK 21. Set BASE to 5318a2bce38e7d2a08aaed51390d89613e977155 with proposals/book2/A at
ac1af84679b1751d9525a78dbb7bd26fb1e4b3b3 and G at 99958a056e021839262311faad933e9d7a7d4d4f.
LIB points to Kotlin 2.5.0 compiler/runtime, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest Core 1.3 jars.
The isolated test compiles internal collaborators together. Engine declarations are reduced to fields used,
the state is a fixture, persistent lists use read-only aliases and the Compose marker is omitted.

```bash
set -euo pipefail
mkdir -p build
o=$(mktemp -d build/signed.XXXXXXXX)
k="$BASE/kernel/src/main/kotlin/studio/kernel"
e="$BASE/engine/src/main/kotlin/studio/engine"
q="$e/query"
l="$BASE/apps/ledger/src/main/kotlin/studio/apps/ledger"
p="$BASE/proposals/book2"
cat > "$o/Lists.kt" <<'KT'
package kotlinx.collections.immutable
typealias PersistentList<T> = List<T>
fun <T> Iterable<T>.toPersistentList(): List<T> = buildList { addAll(this@toPersistentList) }
KT
{
  echo 'package studio.engine.world'
  echo 'import studio.kernel.*'
  sed -n '/^public data class EpisodeKey(/,/^)/p' "$e/world/World.kt"
} > "$o/Key.kt"
echo 'package studio.engine.session
class SessionState' > "$o/State.kt"
{
  grep -E '^(package |import kotlinx.collections|import studio.engine.search)' "$q/NotebookIndex.kt"
  echo 'import studio.engine.world.EpisodeKey
import studio.kernel.StoryDate
import studio.engine.session.SessionState'
  sed -n '/^internal class PageLocation(/,/^)/p; /^public typealias Notebook/p' "$q/NotebookReader.kt"
  echo 'public class Selectors {'
  sed -n '/^    public class NotebookPage /,/^    }/p' "$q/Selectors.kt"
  echo 'public interface NotebookReader {'
  grep -A3 '^        public suspend fun search($' "$q/Selectors.kt"
  echo '} }'
  sed -n '/^internal fun NotebookPage.signedText()/,/^}/p; /^internal fun PersistentList<NotebookPage>.searchLines/,/^}/p;
    /^private const val FIRST /p' "$q/NotebookIndex.kt"
} > "$o/Reader.kt"
sed '/^import androidx.compose.runtime.Immutable$/d; /^@Immutable$/d' "$l/book/Notebook.kt" > "$o/Notebook.kt"
cat > "$o/LinkTest.kt" <<'KT'
package studio.apps.ledger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.apps.ledger.book.find
import studio.engine.query.*
import studio.engine.session.SessionState
import studio.ui.phone.lock.EpisodeOpening

class LinkTest {
    @Test fun actualIndexAndOpening() = runBlocking {
        val fixture = SignedNotebookTest()
        val book = fixture.book
        val state = SessionState()
        val reader = object : NotebookReader {
            override suspend fun search(state: SessionState, text: String) = fixture.all.searchLines(text)
        }
        assertEquals(5, book.find(reader, state, "A", { true }).size)
        assertEquals(4, book.find(reader, state, "CAFE 4", { true }).single().episode)
        assertEquals(5, book.find(reader, state, "?", { true }).size)
        assertEquals(5, book.find(reader, state, "caf", { true }).size)
        assertTrue(book.find(reader, state, "absent", { true }).isEmpty())
        val page = checkNotNull(book.previous())
        val key = EpisodeOpening.PageKey(page.episode, page.signed.id)
        val lock = EpisodeOpening(6, "6", EpisodeOpening.Finished(5, null, key),
            EpisodeOpening.Lexicon("A", "B"), EpisodeOpening.Notice("n", 80))
        val shown = lock.screen as EpisodeOpening.Lock
        val visit = checkNotNull(lock.openPage(shown))
        assertSame(page, book.fromChip(page, 6, visit.target.episode, visit.target.id))
        assertNotNull(lock.advanceTo(80))
        assertTrue(lock.back(visit))
        assertNull(lock.openPage(shown))
        assertTrue(book.find(reader, state, "A", { false }).isEmpty())
        assertTrue(book.pages.isEmpty())
    }
}
KT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
j=(java -Xmx400m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
   -Djava.io.tmpdir="$PWD/$o")
sources=("$k"/{Ids,StoryTime,Outcome,Problem,SourceRef,Fold}.kt "$l/page/PageLayout.kt" "$o"/*.kt
  "$e"/search/{SearchIndex,Query,Rank}.kt "$p/A/P35.05/src" "$p/A/P35.10/src" "$p/G/P32.12/src" signed/src)
"${j[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
  -classpath "$cp" "${sources[@]}" -d "$o/test.jar"
run=("${j[@]}" -cp "$o/test.jar:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.apps.ledger.SignedNotebookTest studio.apps.ledger.LinkTest
"${run[@]}" studio.apps.ledger.NotebookMemoryTest studio.apps.ledger.LongPageTest studio.ui.phone.EpisodeOpeningTest
```

Still open are production archive and session handoff, locked-screen host, real season, module and device checks.
Keep P25.25, owner GO, approved immutable P26.01, independent chapter reviews, CAST-01, LOG_ROW and 2D fallback.
No integration or formal acceptance.
