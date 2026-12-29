package studio.apps.ledger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.apps.ledger.book.NotebookMemory
import studio.apps.ledger.book.NotebookMemory.Page
import studio.apps.ledger.book.NotebookMemory.Signed
import studio.apps.ledger.book.NotebookPage
import studio.apps.ledger.page.LongPage
import studio.apps.ledger.page.PageRun
import studio.kernel.StoryDate
import studio.ui.phone.lock.EpisodeOpening
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

@Suppress("MagicNumber")
class NotebookMemoryTest {
    private val runs = listOf(
        PageRun.Text("Token "), PageRun.Blank(1), PageRun.Text("."),
        PageRun.LineBreak, PageRun.Text("Beta "), PageRun.Blank(0),
    )

    private fun signed(
        episode: Int,
        date: StoryDate = StoryDate(2032, 1, episode),
        id: String = "page",
        words: List<String?> = listOf("?", "Café $episode"),
    ) = Signed(episode, id, date, runs, words)

    private val book = checkNotNull(NotebookMemory.from(6, listOf(4, 3, 6, 1, 5).map { signed(it) }))

    @Test
    fun fiveCommittedPagesHaveNoGapAndPreserveRepeatedLocalIds() {
        assertEquals(listOf(6, 5, 4, 3, 1), book.pages.map { it.episode })
        assertEquals(5, book.pages.size)
        assertNull(book.open(2, "page"))
        assertEquals("Token Café 3.\nBeta ?", book.open(3, "page")?.signed?.text)
        assertEquals(listOf("?", "Café 6"), book.open(6, "page")?.words)
        assertEquals("6 Jan 2032", book.pages.first().signed.date)
    }

    @Test
    fun foldedSearchIncludesPrintedLinesAndEnteredWordsWithoutChangingInk() {
        assertEquals(listOf(4), book.search("CAFE 4").map { it.episode })
        assertEquals(book.pages, book.search("beta"))
        assertEquals(book.pages, book.search("?"))
        assertEquals(emptyList<Page>(), book.search("  "))
        assertTrue(book.search("absent").isEmpty())
        assertEquals("Token Café 4.\nBeta ?", book.search("token café 4").single().signed.text)
    }

    @Test
    fun ordersByRealDatesAcrossYearBoundariesAndBreaksTiesByEpisode() {
        val later = StoryDate(2032, 1, 1)
        val old = StoryDate(2031, 12, 31)
        val rows = listOf(signed(6, old), signed(1, later), signed(3, later))
        val result = checkNotNull(NotebookMemory.from(6, rows))
        assertEquals(listOf(3, 1, 6), result.pages.map { it.episode })
    }

    @Test
    fun answersRemainSearchableWhenAdjacentDigitChangesTimeFolding() {
        val run = listOf(PageRun.Text("1"), PageRun.Blank(0))
        val signed = Signed(1, "s", StoryDate(2032, 1, 1), run, listOf(".22"))
        val result = checkNotNull(NotebookMemory.from(1, listOf(signed)))
        assertEquals("1.22", result.search(".22").single().signed.text)
        assertEquals(result.pages, result.search("1:22"))
    }

    @Test
    fun actualOpeningChipTargetsOnlyItsOwnSignedPageAndReturnsToLock() {
        val key = EpisodeOpening.PageKey(5, "page")
        val opening = EpisodeOpening(
            6, "6", EpisodeOpening.Finished(5, null, key),
            EpisodeOpening.Lexicon("previous", "page"), EpisodeOpening.Notice("n", 20),
        )
        val lock = opening.screen as EpisodeOpening.Lock
        val visit = checkNotNull(opening.openPage(lock))
        assertSame(book.open(5, "page"), book.fromChip(6, visit.target.episode, visit.target.id))
        assertTrue(opening.back(visit))
        assertNull(opening.openPage(lock))
        assertNull(book.fromChip(6, 5, "other"))
        assertNull(book.fromChip(6, 4, "page"))
        assertNull(book.fromChip(5, 4, "page"))
    }

    @Test
    fun aMissingPreviousPageNeverFallsBackToTheLatestOlderPage() {
        val day = checkNotNull(NotebookMemory.from(3, listOf(signed(1))))
        assertNull(day.fromChip(3, 2, "page"))
        assertNull(day.fromChip(3, 1, "page"))
        assertTrue(checkNotNull(NotebookMemory.from(1, emptyList())).pages.isEmpty())
    }

    @Test
    fun longPageKeepsEveryEntryInRunOrderIncludingUnknownTokens() {
        val words = List(80) { if (it % 2 == 0) "?" else "a" }
        val blanks = words.indices.map { PageRun.Blank(it) }
        val layout = LongPage(blanks, listOf("a", "?"), 360, 640, 40, 80, { 12 }, { 52 }, { true }, {})
        assertEquals(0, layout.remaining(words))
        assertEquals(1, layout.remaining(words.dropLast(1)))
        val input = Signed(1, "x", StoryDate(2032, 1, 1), blanks, words)
        val page = checkNotNull(NotebookMemory.from(1, listOf(input))).pages.single()
        assertEquals(words.joinToString(""), page.signed.text)
        assertEquals(words, page.words)
    }

    @Test
    fun openedPagesAndSearchResultsAreDetachedFromMutableInput() {
        val original = runs.toMutableList()
        val words = mutableListOf("?", " Alpha ")
        val pages = mutableListOf(Signed(1, "s", StoryDate(2032, 1, 1), original, words))
        val result = checkNotNull(NotebookMemory.from(1, pages))
        pages.clear()
        original.clear()
        words.clear()
        val hits = result.search("Alpha")
        assertEquals("Token  Alpha .\nBeta ?", hits.single().signed.text)
        assertEquals(listOf("?", " Alpha "), hits.single().words)
        for (list in listOf(result.pages, hits, hits.single().words)) {
            assertThrows(UnsupportedOperationException::class.java) { (list as MutableList<*>).clear() }
        }
    }

    @Test
    fun duplicateFutureInvalidAndUnfinishedPagesAreRejected() {
        val one = signed(1)
        assertNull(NotebookMemory.from(1, listOf(one, one)))
        assertNull(NotebookMemory.from(1, listOf(signed(2))))
        assertNull(NotebookMemory.from(1, listOf(signed(1, id = " "))))
        assertNull(NotebookMemory.from(1, listOf(signed(1, StoryDate(2032, 2, 30)))))
        assertNull(NotebookMemory.from(1, listOf(signed(1, StoryDate(2032, 13, 1)))))
        for (words in listOf(listOf("x"), listOf("x", null), listOf("x", " "), listOf("x", "y", "z"))) {
            assertNull(NotebookMemory.from(1, listOf(signed(1, words = words))))
        }
    }

    @Test
    fun unsignedEmptyAndAmbiguousBlankPositionsAreRejected() {
        for (positions in listOf(emptyList(), listOf(0, 0), listOf(0, 2), listOf(-1, 0))) {
            val input = Signed(
                1, "s", StoryDate(2032, 1, 1), positions.map { PageRun.Blank(it) }, positions.map { "?" },
            )
            assertNull(NotebookMemory.from(1, listOf(input)))
        }
    }

    @Test
    fun selectorsReachOnlyReviewedFieldsAndReturnTypesIncludingGenericElements() {
        val allowed = mapOf(
            NotebookMemory::class.java to setOf(
                "Companion", "current", "pages", "getPages", "open", "search", "fromChip",
            ),
            NotebookMemory.Companion::class.java to setOf("from"),
            Page::class.java to setOf("episode", "signed", "words", "getEpisode", "getSigned", "getWords"),
            NotebookPage::class.java to setOf("id", "date", "text", "getId", "getDate", "getText"),
        )
        val seen = mutableSetOf<Type>()
        fun visit(type: Type) {
            if (type == String::class.java || type == Int::class.java || !seen.add(type)) return
            if (type is ParameterizedType) {
                assertEquals(List::class.java, type.rawType)
                visit(type.actualTypeArguments.single())
                return
            }
            val klass = type as Class<*>
            val fields = klass.declaredFields.filterNot { it.isSynthetic }
            val methods = klass.declaredMethods.filterNot { it.isSynthetic }
            assertEquals(klass.name, allowed[klass], (fields.map { it.name } + methods.map { it.name }).toSet())
            fields.forEach { visit(it.genericType) }
            methods.forEach { visit(it.genericReturnType) }
        }
        visit(NotebookMemory::class.java)
        assertTrue(seen.containsAll(allowed.keys))
    }
}
