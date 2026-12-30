package studio.panel

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.script.model.seal.BuildMark
import java.io.File
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Where a tap goes from one hand to the next: he makes room, a page is written anew, another evening begins. */
class TheTapAtTheSeamsTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH) { it.toByte() })
    private val folder by lazy { File(disk.root, "panel") }
    private val drawer by lazy { File(folder, mark.value) }
    private val page by lazy { File(drawer, "page.jsonl") }
    private val day = PanelDay(SOME_DAY)
    private val here = PanelLine(season = ONE, episode = ONE, line = FEW, edition = ONE)

    private fun nextStart() = PanelDesk(folder, mark, ShownLine(MiniTitle::script)) { PanelNow(day, HOUR_MS) }

    private fun invited() = nextStart().apply { agree(PanelYes(promise = ONE, counts = ONE, day = day)) }

    private fun written() = nextStart().page.value.records

    /** Nothing fits on the disk during [evening], and then he makes room. */
    private fun full(evening: () -> Unit) {
        val aside = File(disk.root, "aside")
        assertTrue(drawer.renameTo(aside) && drawer.createNewFile())
        evening()
        assertTrue(drawer.delete() && aside.renameTo(drawer))
    }

    /** From here on the ring says "Noted", and the app may end before the six seconds are over. */
    @Test
    fun aTapThatHeCanStillTakeBackIsWrittenAsSoonAsThereIsRoom() {
        val desk = invited()
        full { desk.tap(here) }
        desk.back()
        assertTrue(desk.kept.value)
        assertEquals(listOf<PanelRecord>(PanelRecord.Lost(here, day)), written())
    }

    @Test
    fun theFirstThingAfterAFullDiskStandsOnHisPageOnce() {
        val desk = invited()
        full { desk.lost(here, null) }
        desk.answered(here, AfterQuestion.NEXT_TONIGHT, AfterAnswer.YES)
        val answer = PanelRecord.Answer(here, day, AfterQuestion.NEXT_TONIGHT, AfterAnswer.YES)
        assertEquals(listOf(PanelRecord.Lost(here, day), answer), written())
    }

    /** A phone that dies while the page is written anew must find the older one whole. */
    @Test
    fun theOlderPageLiesThereUntilTheNewOneIsWhole() {
        val desk = invited()
        desk.lost(here, null)
        val older = File(disk.root, "older")
        Files.createLink(older.toPath(), page.toPath())
        val before = page.readText()
        desk.tap(here, LostWhy.WHO)
        assertNotEquals(before, page.readText())
        assertEquals(before, older.readText(), "written over itself")
    }

    /** One desk goes with him from one evening into the next. */
    @Test
    fun atTheStartOfTheNextEveningHeStandsNoLongerAtTheLastLineOfTheOldOne() {
        val desk = invited()
        MiniPhone(Kept()).use { phone ->
            phone.playAll(FIRST_CHAT + HINT_AND_RIGHT_TIME + PICTURES_AND_SEARCH + PROOF_AND_PAGE)
            desk.see(phone.state)
            assertEquals(ONE, desk.line.value?.episode)
            phone.act(Intent.StartEpisode(NEXT))
            val start = phone.seen.first { it.episode.episode == NEXT && it.status == SessionStatus.PLAYING }
            desk.see(start)
            assertEquals(MiniTitle.script(start.episode).lineAt(NOTHING), desk.line.value)
        }
    }

    private companion object {
        const val NOTHING = 0
        const val ONE = 1
        const val NEXT = 2
        const val FEW = 3
        const val SOME_DAY = 20_000
    }
}
