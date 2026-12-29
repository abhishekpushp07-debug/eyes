package studio.apps.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.files.archive.BookRow
import studio.apps.files.archive.RevealedArchive
import studio.apps.files.list.FilesList
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.SeedEntry

internal class RevealedArchiveTest {
    private val id = AssetId("archive")
    private val thread = ThreadId("older")
    private val date = StoryDate(YEAR, ONE, ONE)
    private val start = StoryInstant(date, StoryClock(MIDNIGHT))
    private val details = FileDetails("a", "A", date)
    private val folder = FileDef(id, details, FileContent.OldChat(thread), FileVisibility.Always)
    private val history =
        List(COUNT) { index ->
            val minute = index + (index / PER_DAY) * DAY
            SeedEntry((index - COUNT) * GAP, thread, start + minute.toLong(), ContactId("sender"), "Row $index")
        }
    private var scope = inventory(folder)

    private fun inventory(file: FileDef) = FilesList.project(listOf(file), FileDef::id) { true }

    private fun open(entries: List<SeedEntry>) = RevealedArchive.open(id, { scope }) { entries }

    @Test
    fun missingAndNonArchiveFilesNeverRequestAHistory() {
        assertNull(RevealedArchive.open(AssetId("hidden"), { scope }) { error("unrevealed") })
        scope = inventory(folder.copy(source = FileContent.Image(id)))
        assertNull(RevealedArchive.open(id, { scope }) { error("wrong file kind") })
    }

    @Test
    fun eightRowsKeepBothDatesAndOriginalNegativeSequences() {
        val data = history.toMutableList()
        val view = checkNotNull(open(data))
        data.clear()
        val rows = checkNotNull(view.book).rows
        assertEquals(listOf(date, (start + DAY.toLong()).date), rows.filterIsInstance<BookRow.Day>().map { it.date })
        assertEquals(history, rows.filterIsInstance<BookRow.Message>().map { it.entry })
        val first = history.first()
        assertEquals(Input.Submit(ONE, thread, first.seq.toInt()), view.answer(first.seq, ONE))
        assertEquals(Input.SavePin(thread, first.seq.toInt()), view.save(first.seq))
        assertNull(view.save(first.seq.inc()))
        assertNull(view.answer(first.seq + WRAP, ONE))
    }

    @Test
    fun switchingToAnIdenticalInventoryRevokesAllPriorActionsAndSearch() {
        val view = checkNotNull(open(history))
        scope = inventory(folder)
        assertNull(view.book)
        assertNull(view.save(history.last().seq))
        assertNull(view.answer(history.last().seq, ONE))
        assertNull(
            RevealedArchive.open(id, { scope }) {
                scope = inventory(folder)
                history
            },
        )
    }

    @Test
    fun rejectForeignDuplicateLiveOutOfRangeAndUnorderedRows() {
        val row = history.first()
        assertNull(open(listOf(row.copy(thread = ThreadId("different")))))
        assertNull(open(listOf(row, row)))
        assertNull(open(listOf(row.copy(seq = MIDNIGHT.toLong()))))
        assertNull(open(listOf(row.copy(seq = Int.MIN_VALUE.toLong().dec()))))
        assertNull(open(listOf(row.copy(at = StoryInstant(Long.MAX_VALUE)))))
        assertNull(open(history.reversed()))
        assertNull(open(listOf(row.copy(at = start + DAY.toLong()), history[ONE])))
    }

    private companion object {
        const val COUNT = 8
        const val YEAR = 2024
        const val ONE = 1
        const val MIDNIGHT = 0
        const val GAP = 2L
        const val PER_DAY = 4
        const val DAY = 1_440
        const val WRAP = 4_294_967_296L
    }
}
