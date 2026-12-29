package studio.engine

import kotlinx.collections.immutable.*
import org.junit.Assert.*
import org.junit.Test
import studio.engine.query.NotebookPage
import studio.engine.query.PageLocation
import studio.engine.session.HistoryCorrection
import studio.engine.session.HistoryRepair.*
import studio.engine.session.PageBoundary.Snapshot
import studio.engine.session.SeasonFlow.*
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.*
import studio.script.model.ir.Presentation

internal class HistoryCorrectionTest {
    private val key = EpisodeKey(TitleId("sample"), SeasonId("unit"), 2)
    private val first = key.copy(episode = 1)
    private val source = Source(key, ThreadId("thread"), "fixed")
    private val pin = PinId("earned")
    private val stub = Closed(source.thread, "2000-01-02", "end")
    private val old = Edition(key, 1, "same", "one")
    private val edit = old.copy(version = 2, contentHash = "two")
    private val change = edit.copy(version = 3, structureHash = "other", contentHash = "three")
    private val prior = Carry(flags = persistentSetOf(FlagId("PRIOR")))
    private val carry = Carry(inventory = Inventory(persistentMapOf(pin to PinState(4))))
    private val attempt = InteractionRecord(7, Presentation.CARD, AttemptState.RESOLVED, 1, 0, persistentListOf(), 0)
    private val replay = Replay(87L, persistentListOf(41, 53, 62))
    private val result = EpisodeResult(carry, Stats(inputs = 3), persistentListOf(attempt), 8L, 33L, replay)
    private val facts = checkNotNull(SeasonFacts.start(
        SeasonRoster(emptySet(), mapOf(source.thread to emptyList()), setOf(source.thread)),
    ).getOrNull())
    private val row = Stored(key, result, facts)
    private val records = listOf(Stored(first, EpisodeResult(prior, Stats()), facts), row)
    private val checkpoint = Checkpoint(1, 3, null, records)
    private val words = persistentListOf("signed")
    private val page = NotebookPage(
        PageLocation(key, 0, StoryDate(2000, 1, 2)), persistentListOf(persistentListOf(null)), words, words,
    )

    // Use the same immutable append as the ending writer, without a pack or a world constructor.
    private fun snapshot(pages: List<NotebookPage>) = checkNotNull(
        Snapshot.restore(Checkpoint(1, 0, Active(first, Journal()), emptyList())) { null },
    ).advance(checkpoint, pages)

    private val original = snapshot(listOf(page))
    private var selected: Snapshot? = original
    private fun repair(saved: Snapshot = original, record: Stored = row) =
        HistoryCorrection(saved, record, old, listOf(stub), mapOf(pin to source)) { selected }
    private val correction = repair()

    private inner class Mini(
        override val edition: Edition,
        val route: List<Int> = listOf(41, 53, 62),
        val attempts: List<InteractionRecord> = listOf(attempt),
        val interim: Map<Int, List<InteractionRecord>> = emptyMap(),
        val onFind: () -> Unit = {},
    ) : HistoryCorrection.Pack {
        val seen = mutableListOf<Int>()
        val line = Line(source, edition.contentHash)

        override fun find(source: Source): Line? {
            onFind()
            return line.takeIf { it.source == source }
        }

        override fun open(seed: Long, prior: Carry): HistoryCorrection.Cursor {
            assertEquals(87L, seed)
            assertSame(this@HistoryCorrectionTest.prior, prior)
            return object : HistoryCorrection.Cursor {
                var position = 0
                override val ended get() = position == route.size
                override val settled get() = interim[position] ?: if (position >= 2) attempts else emptyList()
                override val lines get() = listOf(line).also { assertTrue(ended) }
                override fun consume(code: Int): Boolean {
                    seen.add(code)
                    if (route[position] != code) return false
                    position++
                    return true
                }
            }
        }
    }

    @Test fun correctedWordsRequireTheSavedRouteAndKeepTheSignedOriginal() {
        val pack = Mini(edit)
        val reading = checkNotNull(correction.refresh(pack))
        assertEquals(listOf(41, 53, 62), pack.seen)
        assertTrue(reading.history.sameStructure)
        assertEquals(pack.line, (reading.history.threads.single() as Conversation).lines.single())
        assertEquals(pack.line, reading.history.open(pin))
        assertSame(page, reading.pages.single())
        assertEquals("signed", page.text)
        assertEquals(edit, correction.lastFit)
    }

    @Test fun divergenceStopsAtFirstFailureAndLeavesTheOldRecordUntouched() {
        val pack = Mini(change, listOf(41, 57, 62))
        val before = result.toString().encodeToByteArray()
        val reading = checkNotNull(correction.refresh(pack))
        assertEquals(listOf(41, 53), pack.seen)
        assertEquals(1, reading.history.cleanCodes)
        assertFalse(reading.history.sameStructure)
        assertEquals(listOf(stub), reading.history.threads)
        assertEquals(setOf(pin), reading.history.held)
        assertEquals(pack.line, reading.history.open(pin))
        assertNull(reading.history.open(PinId("other")))
        assertSame(page, reading.pages.single())
        val stored = original.checkpoint.results.last()
        assertSame(row, stored)
        assertSame(facts, stored.facts)
        assertEquals(setOf(source.thread), stored.facts.threads)
        assertSame(carry, stored.result.carry)
        assertSame(result, stored.result)
        assertSame(replay, stored.result.replay)
        assertArrayEquals(before, stored.result.toString().encodeToByteArray())
        assertEquals(old, correction.lastFit)
    }

    @Test fun previousFitMustReplayAgainBeforeItsWholeTranscriptIsUsed() {
        correction.refresh(Mini(edit))
        val fitted = Mini(edit)
        val broken = Mini(change, emptyList())
        val view = checkNotNull(correction.refresh(broken, listOf(Mini(old), fitted))).history
        assertEquals(replay.codes, fitted.seen)
        assertEquals(0, view.cleanCodes)
        assertEquals(listOf(fitted.line), (view.threads.single() as Conversation).lines)
        val stale = Mini(edit, listOf(41))
        assertEquals(listOf(stub), correction.refresh(broken, listOf(stale))?.history?.threads)
        assertEquals(edit, correction.lastFit)
    }

    @Test fun wrongAttemptStopsEvenOnSameStructureAndMissingAttemptNeverFits() {
        val wrong = Mini(edit, attempts = listOf(attempt.copy(tries = 2)))
        val view = checkNotNull(correction.refresh(wrong)).history
        assertEquals(1, view.cleanCodes)
        assertEquals(listOf(41, 53), wrong.seen)
        assertEquals(listOf(stub), view.threads)
        assertEquals(listOf(stub), correction.refresh(Mini(edit, attempts = emptyList()))?.history?.threads)
        assertEquals(old, correction.lastFit)
    }

    @Test fun aLaterValidEndCannotHideDuplicateOrWithdrawnSettlements() {
        val duplicate = listOf(attempt, attempt)
        for ((frames, count) in listOf(
            mapOf(0 to duplicate) to 0,
            mapOf(2 to duplicate) to 1,
            mapOf(0 to listOf(attempt)) to 0,
        )) {
            val pack = Mini(edit, interim = frames)
            val view = checkNotNull(correction.refresh(pack)).history
            assertEquals(count, view.cleanCodes)
            assertEquals(listOf(stub), view.threads)
            assertEquals(old, correction.lastFit)
        }
    }

    @Test fun incompleteEndAndExtraCodesCannotFitButAnUnrelatedStructuralEditCan() {
        for (route in listOf(listOf(41), listOf(41, 53, 62, 74))) {
            assertEquals(listOf(stub), correction.refresh(Mini(change, route))?.history?.threads)
        }
        assertEquals(old, correction.lastFit)
        assertEquals(3, correction.refresh(Mini(change))?.history?.cleanCodes)
        assertEquals(change, correction.lastFit)
    }

    @Test fun unavailableOriginalIsHeldAndAnEmptyVerifiedEpisodeStaysEmpty() {
        val pack = Mini(edit)
        selected = Snapshot.restore(checkpoint) { null }
        assertNull(correction.refresh(pack))
        assertTrue(pack.seen.isEmpty())
        val empty = snapshot(emptyList())
        selected = empty
        assertTrue(checkNotNull(repair(empty).refresh(pack)).pages.isEmpty())
    }

    @Test fun pageNumbersAreLocalAndUnsignedOrDuplicateEntriesAreHeld() {
        val other = NotebookPage(PageLocation(first, 0, page.date), page.lines, words, words)
        val both = snapshot(listOf(page, other))
        selected = both
        assertEquals(listOf(page), repair(both).refresh(null)?.pages)
        val unsigned = NotebookPage(PageLocation(key, 0, page.date), page.lines, words)
        for (bad in listOf(listOf(unsigned), listOf(page, page))) {
            val invalid = snapshot(bad)
            selected = invalid
            assertNull(repair(invalid).refresh(Mini(edit)))
        }
    }

    @Test fun staleRowAndReentrantWithdrawalCannotAdvanceTheFit() {
        assertNull(repair(record = row.copy()).refresh(Mini(edit)))
        val pack = Mini(edit) {
            assertNull(correction.refresh(null))
            selected = snapshot(listOf(page))
        }
        assertNull(correction.refresh(pack))
        assertEquals(old, correction.lastFit)
        assertNull(correction.refresh(null))
    }
}
