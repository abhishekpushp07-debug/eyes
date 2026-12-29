package studio.apps.ledger

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import studio.apps.ledger.book.NotebookMemory.Page
import studio.apps.ledger.book.SignedNotebook
import studio.apps.ledger.book.find
import studio.apps.ledger.page.CommittedLongPage
import studio.apps.ledger.page.PageRun
import studio.engine.query.NotebookPage
import studio.engine.query.NotebookReader
import studio.engine.query.searchLines
import studio.engine.session.SessionState
import studio.kernel.SeasonId

internal class CommittedLongPageTest {
    private val fixture = SignedNotebookTest()
    private val book = fixture.book
    private val page = checkNotNull(book.previous())
    private var focused = true
    private val view = CommittedLongPage(book) { focused }

    private fun CommittedLongPage.open(shown: Page) = select(shown, 320, 640, 48, { 16 }, { it.length * 10 })

    private fun CommittedLongPage.Chip.press() = press(320, 640, 48, { 16 }, { it.length * 10 })

    @Test fun onlyTheExactNumberedChipOfThisOpeningCanReplaceThePage() {
        val pair = checkNotNull(SignedNotebook.from(fixture.key, listOf(
            fixture.archive(5), fixture.archive(5, 10, words = listOf("?", "unit")),
        )))
        var checks = 0
        val host = CommittedLongPage(pair) {
            checks++
            true
        }
        assertNull(host.previousChip(6))
        assertNull(host.previousChip(6, 1))
        assertNull(host.previousChip(5, 10))
        val stale = checkNotNull(host.previousChip(6, 0))
        host.clear()
        checks = 0
        assertNull(stale.press())
        assertEquals(0, checks)
        val first = checkNotNull(host.previousChip(6, 0))
        val other = checkNotNull(host.previousChip(6, 10))
        val sheet = checkNotNull(other.press())
        checks = 0
        assertNull(first.press())
        assertNull(other.press())
        assertEquals(0, checks)
        assertEquals("unit", sheet[3]?.text)
    }

    @Test fun removalBlocksChipCreationOrActivationAndNeverReplaysAfterRefocus() {
        focused = false
        assertNull(view.previousChip(6))
        focused = true
        assertNull(view.previousChip(6))
        for (revokeOn in 1..2) {
            val fresh = checkNotNull(SignedNotebook.from(fixture.key, fixture.all))
            var remaining = Int.MAX_VALUE
            val host = CommittedLongPage(fresh) { --remaining > 0 }
            val chip = checkNotNull(host.previousChip(6))
            remaining = revokeOn
            assertNull(chip.press(320, 640, 48, { error("text") }, { error("ink") }))
            remaining = Int.MAX_VALUE
            assertNull(chip.press())
            assertNull(host.previousChip(6))
            assertTrue(fresh.pages.isEmpty())
        }
    }

    @Test fun deferredFramesUseTheCurrentViewportAndSpeechKeepsReadingOrder() {
        val words = List(13) { "unit $it" }
        val original = fixture.archive(5, words = words, lines = words.chunked(4).map { line -> line.map { null } })
        val host = CommittedLongPage(checkNotNull(SignedNotebook.from(fixture.key, listOf(original)))) { true }
        val chip = checkNotNull(host.previousChip(6))
        val sheet = checkNotNull(chip.press(150, 120, 48, { 10 }, { 140 }))
        fun frame(scroll: Int) = buildList {
            sheet.draw(scroll) { box, y, text ->
                assertEquals(140, box.widthPx)
                add(text to y)
            }
        }
        assertEquals(listOf("unit 0" to 0, "unit 1" to 48, "unit 2" to 96), frame(Int.MIN_VALUE))
        assertEquals(listOf("unit 1" to 0, "unit 2" to 48, "unit 3" to 96), frame(48))
        assertEquals(listOf("unit 10" to -24, "unit 11" to 24, "unit 12" to 72), frame(Int.MAX_VALUE))
        val spoken = mutableListOf<String>()
        for (index in -1..13) sheet.speak(index, spoken::add)
        assertEquals(words, spoken)
    }

    @Test fun replacingThePageDuringPaintCancelsTheRestOfTheFrameAndQueuedSpeech() {
        val sheet = checkNotNull(view.previousChip(6)?.press())
        val seen = mutableListOf<String>()
        val queued = { sheet.speak(1, seen::add) }
        lateinit var next: CommittedLongPage.Sheet
        sheet.draw(0) { _, _, text ->
            seen.add(text)
            next = checkNotNull(view.open(page))
        }
        queued()
        sheet.draw(0) { _, _, _ -> error("stale draw") }
        next.speak(1, seen::add)
        assertEquals(listOf("A ", "Café 5"), seen)
        next.draw(0) { _, _, text ->
            seen.add(text)
            focused = false
        }
        focused = true
        next.speak(1, seen::add)
        assertEquals(listOf("A ", "Café 5", "A "), seen)
        assertTrue(book.pages.isEmpty())
    }

    @Test fun blockedPressDoesNotResolveOrReplayWhenFocusReturns() {
        val live = checkNotNull(view.open(page))
        for (available in listOf(false, true)) {
            focused = available
            assertNull(view.select({ error("lookup") }, 320, 640, 48, { error("text") }, { error("word") }))
            assertNull(live[1])
        }
        assertTrue(book.pages.isEmpty())
    }

    @Test fun resolveMayMissReplaceOrLoseAuthorityBeforeMeasurement() {
        val live = checkNotNull(view.open(page))
        fun press(resolve: SignedNotebook.() -> Page?) =
            view.select(resolve, 320, 640, 48, { error("late text") }, { error("late word") })
        assertNull(press { fromChip(page, 6, 5, "missing") })
        assertEquals("?", live[3]?.text)
        lateinit var fresh: CommittedLongPage.Sheet
        assertNull(press {
            fresh = checkNotNull(view.open(page))
            previous()
        })
        assertNull(live[3])
        assertEquals("?", fresh[3]?.text)
        assertNull(press {
            focused = false
            page
        })
        focused = true
        assertNull(fresh[3])
        assertNull(view.open(page))
    }

    @Test fun retainedCellsRecheckPrintAndHandwritingAtDrawAndSpeechTime() {
        val sheet = checkNotNull(view.select({ fromChip(page, 6, 5, page.signed.id) }, 320, 640, 48, { 16 }, { 40 }))
        val print = checkNotNull(sheet[0])
        val ink = checkNotNull(sheet[1])
        assertEquals("A ", print.text)
        assertEquals("Café 5", ink.text)
        val next = checkNotNull(view.open(page))
        assertNull(print.box)
        assertNull(ink.text)
        val last = checkNotNull(next[3])
        focused = false
        assertNull(last.text)
        focused = true
        assertNull(last.box)
        assertEquals(0, next.size)
    }

    @Test fun lazyAuthorityCanClearOrReplaceBeforeAStoredCellReturnsInkOrPrintedRuns() {
        var nested: (() -> Unit)? = null
        val host = CommittedLongPage(book) {
            val action = nested
            nested = null
            action?.invoke()
            true
        }
        val old = checkNotNull(host.open(page)?.get(0))
        lateinit var fresh: CommittedLongPage.Cell
        nested = { fresh = checkNotNull(host.open(page)?.get(1)) }
        assertNull(old.box)
        nested = { error("retired cell reached authority") }
        assertNull(old.text)
        nested = host::clear
        assertNull(fresh.text)
        assertNull(fresh.box)
        assertEquals("?", host.open(page)?.get(3)?.text)
    }

    @Test fun sameDayHasTwoAddressesAndASecondVisitRetiresTheFirst() {
        val pair = checkNotNull(SignedNotebook.from(fixture.key, listOf(
            fixture.archive(5), fixture.archive(5, 1, words = listOf("?", "unit")),
        )))
        val reader = CommittedLongPage(pair) { true }
        assertNull(pair.previous())
        val first = checkNotNull(reader.open(checkNotNull(pair.previous(0))))
        val other = checkNotNull(pair.previous(1))
        val next = checkNotNull(reader.open(other))
        assertNull(first[0])
        assertEquals(0, first.size)
        assertEquals(listOf("A ", "?", "B ", "unit"), List(next.size) { next[it]?.text })
        assertEquals(40, next[1]?.box?.widthPx)
        val again = checkNotNull(reader.open(other))
        assertNull(next[1])
        assertEquals(4, again.size)
        assertNull(again[-1])
        assertNull(again[4])
        reader.clear()
        assertNull(again[3])
    }

    @Test fun equalCopiesOtherSeasonsAndMissingOriginalCannotAuthorizeMeasurement() {
        val otherKey = fixture.key.copy(season = SeasonId("s2"))
        val other = fixture.archive(5, episode = otherKey.copy(episode = 5))
        assertNull(SignedNotebook.from(fixture.key, null))
        assertNull(SignedNotebook.from(fixture.key, listOf(other)))
        val same = checkNotNull(SignedNotebook.from(fixture.key, fixture.all))
        val foreign = checkNotNull(SignedNotebook.from(otherKey, listOf(other)))
        val live = checkNotNull(view.open(page))
        for (old in listOf(checkNotNull(same.previous()), checkNotNull(foreign.previous()),
            Page(page.episode, page.signed, page.words))) {
            assertEquals(page.signed.text, old.signed.text)
            assertNull(book.fromChip(old, 6, 5, page.signed.id))
            assertNull(view.select(old, 320, 640, 48, { error("text") }, { error("word") }))
        }
        assertEquals("?", live[3]?.text)
    }

    @Test fun authorityCheckMayReplaceOrClearTheSelectionBeforeMeasurement() {
        var nested: (() -> Unit)? = null
        lateinit var fresh: CommittedLongPage.Sheet
        val host = CommittedLongPage(book) {
            val action = nested
            nested = null
            action?.invoke()
            true
        }
        val old = checkNotNull(host.open(page))
        nested = { fresh = checkNotNull(host.open(page)) }
        assertNull(host.select(page, 320, 640, 48, { error("late text") }, { error("late word") }))
        assertEquals("?", fresh[3]?.text)
        nested = { error("retired sheet reached authority") }
        assertNull(old[1])
        nested = host::clear
        assertNull(host.open(page))
        assertNull(fresh[1])
    }

    @Test fun synchronousReselectionCannotPublishOrMeasureTheRestOfTheOldPage() {
        var fresh: CommittedLongPage.Sheet? = null
        val stale = view.select(page, 320, 640, 48, { error("late text") }) {
            check(fresh == null)
            fresh = view.open(page)
            40
        }
        assertNull(stale)
        assertEquals("Café 5", fresh?.get(1)?.text)
        focused = false
        assertEquals(0, fresh?.size)
        focused = true
        assertNull(view.open(page))
    }

    @Test fun withdrawalDuringTheArchiveReadClearsInkAndDiscardsTheRankedResult() = runBlocking {
        val sheet = checkNotNull(view.open(page))
        val resume = CompletableDeferred<Unit>()
        val reads = mutableListOf<String>()
        val reader = object : NotebookReader {
            override suspend fun search(state: SessionState, text: String): List<NotebookPage> {
                reads.add(text)
                if (text.isEmpty()) resume.await()
                return fixture.all.searchLines(text)
            }
        }
        val result = async(start = CoroutineStart.UNDISPATCHED) {
            book.find(reader, SessionState(), "CAFE 5") { focused }
        }
        assertEquals(listOf("CAFE 5", ""), reads)
        book.withdraw()
        assertNull(sheet[1])
        resume.complete(Unit)
        assertTrue(result.await().isEmpty())
        assertEquals(2, reads.size)
    }

    @Test fun removalRequiresFreshPublicationAndPressBeforeAnyLookup() = runBlocking {
        var calls = 0
        val reader = object : NotebookReader {
            override suspend fun search(state: SessionState, text: String): List<NotebookPage> {
                calls++
                return fixture.all.searchLines(text)
            }
        }
        val state = SessionState()
        for (available in listOf(false, true)) assertTrue(book.find(reader, state, "A") { available }.isEmpty())
        val next = checkNotNull(SignedNotebook.from(fixture.key, fixture.all))
        val fresh = CommittedLongPage(next) { true }
        assertNull(fresh.open(page))
        assertEquals(0, calls)
        val hit = next.find(reader, state, "CAFE 5") { true }.single()
        assertEquals(2, calls)
        assertEquals("Café 5", fresh.open(hit)?.get(1)?.text)
    }

    @Test fun rankedHitLeadsAndLiteralHandwritingKeepsEveryBlankInReadingOrder() = runBlocking {
        val ranked = fixture.archive(2)
        val words = List(13) { if (it % 2 == 0) "?" else "unit" }
        val long = fixture.archive(5, words = words, lines = words.chunked(4).map { row -> row.map { null } })
        val pair = checkNotNull(SignedNotebook.from(fixture.key, listOf(long, ranked)))
        val hits = pair.search("?") { if (it.isEmpty()) listOf(long, ranked) else listOf(ranked, ranked) }
        assertEquals(listOf(2, 5), hits.map { it.episode })
        val sheet = checkNotNull(CommittedLongPage(pair) { true }.open(hits.last()))
        assertEquals(words, List(sheet.size) { sheet[it]?.text })
        assertEquals(words.indices.map { PageRun.Blank(it) }, List(sheet.size) { sheet[it]?.box?.run })
        assertEquals(setOf(40), List(sheet.size) { sheet[it]?.box?.widthPx }.toSet())
    }
}
