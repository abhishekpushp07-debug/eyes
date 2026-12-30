package studio.panel

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.session.SessionNotice
import studio.engine.vm.Input
import studio.script.model.seal.BuildMark
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A tester whose app falls over seldom writes a word about it. */
class BrokenTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH))
    private val yes = PanelYes(promise = ONE, counts = ONE)
    private val folder by lazy { disk.root.resolve("panel") }
    private var today = PanelNow(PanelDay(SOME_DAY), HOUR_MS)

    private fun nextStart() = PanelDesk(folder, mark, ShownLine(MiniTitle::script)) { today }

    private fun PanelDesk.broken() =
        page.value.records
            .filterIsInstance<PanelRecord.Broken>()

    /** One start of the app in the middle of the story. */
    private fun start(
        phone: MiniPhone,
        notice: SessionNotice? = null,
    ) = nextStart().apply {
        see(phone.state.copy(notice = notice))
        see(phone.state.copy(notice = notice))
    }

    @Test
    fun aFallIsNotedWhereHeGoesOnAndOnlyOnce() {
        nextStart().agree(yes)
        nextStart().fell()
        assertTrue(nextStart().broken().isEmpty(), "nobody knows yet where it was")
        MiniPhone(Kept()).use { phone ->
            val desk = start(phone)
            val here = assertNotNull(desk.line.value)
            assertEquals(listOf(PanelRecord.Broken(here, today.day, BrokenHow.FELL)), desk.broken())
            today = PanelNow(PanelDay(SOME_DAY + ONE), HOUR_MS)
            assertEquals(ONE, start(phone).broken().size, "the next evening is not another fall")
        }
    }

    @Test
    fun anEpisodeBegunAgainAndAnOlderSaveAreNotedToo() {
        nextStart().agree(yes)
        MiniPhone(Kept()).use { phone ->
            start(phone, SessionNotice.EPISODE_RESTARTED_BY_UPDATE)
            val desk = start(phone, SessionNotice.RESTORED_FROM_BACKUP)
            assertEquals(listOf(BrokenHow.RESTARTED, BrokenHow.BACKUP), desk.broken().map { it.how })
            assertEquals(desk.page.value, PanelFile.read(folder.resolve("${mark.value}/page.jsonl").readText()))
        }
    }

    @Test
    fun withoutHisYesNothingIsKeptAndHeCanTakeItBack() {
        nextStart().fell()
        assertFalse(folder.exists())
        nextStart().agree(yes)
        nextStart().fell()
        nextStart().erase()
        MiniPhone(Kept()).use { assertTrue(start(it).broken().isEmpty()) }
    }

    /** The notice stays on the screen until he taps it away, and he may play on beside it. */
    @Test
    fun aNoticeThatStaysIsOneEvent() {
        nextStart().agree(yes)
        MiniPhone(Kept()).use { phone ->
            val desk = nextStart()
            desk.see(phone.state.copy(notice = SessionNotice.EPISODE_RESTARTED_BY_UPDATE))
            val first = desk.line.value
            phone.play(FIRST_ANSWER)
            desk.see(phone.state.copy(notice = SessionNotice.EPISODE_RESTARTED_BY_UPDATE))
            assertNotEquals(first, desk.line.value)
            assertEquals(ONE, desk.broken().size)
        }
    }

    /** The engine itself says it once: after that the save belongs to the new edition. */
    @Test
    fun anUpdateIsNotedOnceHoweverOftenHeComesBack() {
        nextStart().agree(yes)
        val kept = Kept()
        MiniPhone(kept).use { it.play(FIRST_ANSWER) }
        repeat(STARTS) { evening ->
            today = PanelNow(PanelDay(SOME_DAY + evening), HOUR_MS)
            MiniPhone(kept) { it.asksAgain(NONE).withHashes() }.use { phone ->
                val desk = nextStart().apply { see(phone.state) }
                assertEquals(listOf(BrokenHow.RESTARTED), desk.broken().map { it.how })
            }
        }
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val STARTS = 3
        const val SOME_DAY = 20_000
        val FIRST_ANSWER = Input.Choose(NONE, NONE)
    }
}
