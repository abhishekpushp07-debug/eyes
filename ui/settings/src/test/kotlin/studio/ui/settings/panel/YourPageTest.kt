package studio.ui.settings.panel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.Away
import studio.panel.BrokenHow
import studio.panel.LostWhy
import studio.panel.MissKind
import studio.panel.PanelDay
import studio.panel.PanelDesk
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelNow
import studio.panel.PanelRecord
import studio.panel.PanelWords
import studio.panel.PanelYes
import studio.script.model.seal.BuildMark
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Fixed places in a story that does not exist.
internal class YourPageTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val folder by lazy { File(disk.root, "panel") }
    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH) { it.toByte() })
    private val today = PanelDay(20_000)
    private val at = PanelLine(season = 1, episode = 2, line = 40, edition = 1)
    private val desk by lazy {
        PanelDesk(folder, mark, { null }) { PanelNow(today, 0) }.also { it.agree(PanelYes(WORDING, WORDING)) }
    }
    private var saved: String? = null
    private val state = PageState(OnDesk())
    private val page get() = desk.page.value

    private inner class OnDesk : PageActions {
        override fun agree(yes: PanelYes) = desk.agree(yes)

        override fun say(words: PanelWords) = desk.say(words)

        override fun erase() = desk.erase()

        override fun save(text: String) {
            saved = text
        }

        override suspend fun leave() = desk.forget()
    }

    /** One of every kind, in every shape that a player can bring about. */
    private val everything =
        buildList {
            add(PanelRecord.Left(at, today))
            for (away in Away.entries) add(PanelRecord.Stop(at, today, away))
            for (how in MissKind.entries) for (nth in 1..2) add(PanelRecord.Miss(at, today, how, nth))
            for (option in 0..2) add(PanelRecord.Miss(at, today, MissKind.OPTION, 1, option))
            for (hint in 0..2) add(PanelRecord.Solved(at, today, hint))
            for (why in listOf(null) + LostWhy.entries) add(PanelRecord.Lost(at, today, why))
            for (how in BrokenHow.entries) add(PanelRecord.Broken(at, today, how))
            for (question in AfterQuestion.entries) add(PanelRecord.Answer(at, today, question))
            for (answer in AfterAnswer.entries) add(PanelRecord.Answer(at, today, answer.to, answer))
            add(PanelRecord.Finished(at, today))
            add(PanelRecord.Finished(at.copy(line = 41), today))
            add(PanelRecord.Finished(at, PanelDay(20_001)))
        }

    @Test
    fun thePageSaysAllThatTheFileHolds() {
        val rows = everything.map { it.row() }
        assertEquals(everything.size, rows.toSet().size, "two different records look the same")
        val written = PanelFile(mark, PanelYes(WORDING, WORDING), everything)
        val file = assertNotNull(PanelFile.read(written.text()))
        assertEquals(rows, file.records.map { it.row() })
        assertEquals(0, file.skipped)
    }

    @Test
    fun whatHeSavesIsWhatLiesOnHisPhone() {
        desk.lost(at, LostWhy.WHO)
        desk.say(PanelWords(at, today, "Only for me"))
        state.save(page)
        val onDisk = folder.walk().single { it.name == "page.jsonl" }.readText()
        assertEquals(PanelFile.read(onDisk), PanelFile.read(assertNotNull(saved)))
        assertFalse("Only for me" in assertNotNull(saved))
        state.tick(page.words.single(), on = true)
        state.save(page)
        assertTrue("Only for me" in assertNotNull(saved))
    }

    @Test
    fun withoutTheCountsNothingIsWrittenAndTheRestCanGo() {
        desk.lost(at, null)
        assertFalse(page.offersToErase)
        state.count(page, on = false)
        desk.lost(at.copy(line = 41), null)
        assertEquals(1, page.records.size)
        assertTrue(page.offersToErase)
        state.erase()
        assertEquals(emptyList(), page.records)
        assertFalse(page.offersToErase)
        assertEquals(PanelYes(WORDING, day = today), page.yes)
        assertFalse(folder.walk().filter(File::isFile).any { "lost" in it.readText() })
    }

    @Test
    fun leavingAsksOnceAndLeavesNoFile() {
        desk.lost(at, null)
        desk.say(PanelWords(at, today, "Only for me"))
        assertTrue(folder.walk().any(File::isFile))
        runBlocking { state.leave() }
        assertTrue(folder.exists(), "nothing goes before he was asked")
        state.askToLeave()
        state.stay()
        assertEquals(Leaving.NO, state.leaving)
        state.askToLeave()
        runBlocking { state.leave() }
        assertEquals(Leaving.GONE, state.leaving)
        assertFalse(folder.exists())
        desk.lost(at, null)
        assertFalse(folder.exists())
    }

    @Test
    fun aFileThatStaysIsNotCalledGone() {
        var tries = 0
        val stubborn =
            PageState(
                object : PageActions by OnDesk() {
                    override suspend fun leave(): Boolean =
                        when (++tries) {
                            1 -> false
                            2 -> throw CancellationException("turned")
                            else -> true
                        }
                },
            )
        stubborn.askToLeave()
        runBlocking { stubborn.leave() }
        assertEquals(Leaving.STUCK, stubborn.leaving)
        assertFailsWith<CancellationException> { runBlocking { stubborn.leave() } }
        assertEquals(Leaving.STUCK, stubborn.leaving)
        runBlocking { stubborn.leave() }
        assertEquals(Leaving.GONE, stubborn.leaving)
    }
}
