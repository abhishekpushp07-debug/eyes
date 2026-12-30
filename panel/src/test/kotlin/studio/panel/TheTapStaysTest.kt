package studio.panel

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.script.model.ir.Op
import studio.script.model.seal.BuildMark
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** He taps "This lost me", and in the same second Android ends the app. */
class TheTapStaysTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH) { it.toByte() })
    private val folder by lazy { File(disk.root, "panel") }
    private val drawer by lazy { File(folder, mark.value) }
    private var clock = PanelNow(PanelDay(SOME_DAY), HOUR_MS)

    /** One start of the app. The one before it was ended without a word: nobody told it that he goes. */
    private fun nextStart() = PanelDesk(folder, mark, ShownLine(MiniTitle::script)) { clock }

    private fun invited() = nextStart().apply { agree(PanelYes(promise = ONE, counts = ONE, day = clock.day)) }

    private fun tomorrow() {
        clock = PanelNow(PanelDay(clock.day.number.inc()), clock.epochMs + DAY_MS)
    }

    private fun at(line: Int) = PanelLine(season = ONE, episode = ONE, line, edition = ONE)

    private fun lost(
        line: Int,
        why: LostWhy? = null,
    ) = PanelRecord.Lost(at(line), PanelDay(SOME_DAY), why)

    private fun written() = nextStart().page.value.records

    @Test
    fun theTapIsThereTomorrowWithItsOwnDay() {
        invited().tap(at(FEW))
        tomorrow()
        assertEquals(listOf<PanelRecord>(lost(FEW)), written())
        assertEquals(listOf<PanelRecord>(lost(FEW)), written(), "and no second time")
        assertEquals(setOf("page.jsonl"), drawer.list().orEmpty().toSet())
    }

    @Test
    fun soIsTheReasonThatHeAdded() {
        val desk = invited()
        desk.tap(at(FEW))
        desk.tap(at(FEW), LostWhy.WHO)
        assertEquals(emptyList(), desk.page.value.records, "he can still take it back")
        assertEquals(listOf<PanelRecord>(lost(FEW, LostWhy.WHO)), written())
    }

    @Test
    fun whatHeTookBackIsNotThere() {
        val desk = invited()
        desk.tap(at(FEW))
        desk.tap(null)
        assertEquals(emptyList(), written())
    }

    /** It is written after six seconds, and midnight may lie between. The app may be ended between two steps of that. */
    @Test
    fun whatIsWrittenStandsThereOnce() {
        val desk = invited()
        desk.tap(at(FEW))
        val open = File(drawer, "tapped.json").readBytes()
        tomorrow()
        desk.lost(at(FEW), null)
        File(drawer, "tapped.json").writeBytes(open)
        assertEquals(listOf<PanelRecord>(lost(FEW)), written())
    }

    /** The ring stands closed where he was lost. Who touches it again there says more about the same place. */
    @Test
    fun aSecondTapAtTheSameLineChangesTheFirst() {
        val desk = invited()
        desk.lost(at(ONE), null)
        desk.lost(at(FEW), null)
        desk.tap(at(FEW), LostWhy.TOO_MUCH)
        assertEquals(listOf<PanelRecord>(lost(ONE), lost(FEW, LostWhy.TOO_MUCH)), written())
        val again = nextStart()
        again.tap(at(FEW))
        again.tap(null)
        assertEquals(listOf<PanelRecord>(lost(ONE)), written(), "taken back is taken back")
    }

    /** The truth is that it is not noted, and that nothing is lost if he makes some room. */
    @Test
    fun onAFullDiskNothingIsCalledNotedAndRoomBringsItBack() {
        val desk = invited()
        desk.lost(at(ONE), null)
        assertTrue(desk.kept.value)
        val aside = File(disk.root, "aside")
        assertTrue(drawer.renameTo(aside) && drawer.createNewFile())

        desk.tap(at(FEW), LostWhy.WHO)
        assertFalse(desk.kept.value, "the tap itself")
        desk.lost(at(FEW), LostWhy.WHO)
        desk.say(PanelWords(at(ONE), clock.day, "Who is she?", ticked = true))
        assertFalse(desk.kept.value, "and the record")

        assertTrue(drawer.delete() && aside.renameTo(drawer))
        assertEquals(
            listOf<PanelRecord>(lost(ONE)),
            written(),
            "if the app ends here it is gone, and nobody said otherwise",
        )
        desk.back()
        assertTrue(desk.kept.value)
        assertEquals(listOf<PanelRecord>(lost(ONE), lost(FEW, LostWhy.WHO)), written())
        assertEquals(
            listOf("Who is she?"),
            nextStart()
                .page.value.words
                .map { it.text },
        )
        desk.lost(at(LATER), null)
        assertEquals(listOf(lost(ONE), lost(FEW, LostWhy.WHO), lost(LATER)), written(), "and it goes on as before")
    }

    /** "Leave and delete it all" is stronger than what waits for room. */
    @Test
    fun whatDidNotFitDoesNotComeBackWhenHeHasLeft() {
        val desk = invited()
        assertTrue(drawer.deleteRecursively() && drawer.createNewFile())
        desk.tap(at(FEW))
        assertFalse(desk.kept.value)
        assertTrue(desk.forget())
        desk.lost(at(FEW), null)
        desk.back()
        assertFalse(folder.exists())
    }

    /** The disk can fill up in the six seconds. What lay there at the tap stays until the page has it. */
    @Test
    fun aTapIsNotThrownAwayForAPageThatCannotBeWritten() {
        val desk = invited()
        val page = File(drawer, "page.jsonl")
        val before = page.readBytes()
        desk.tap(at(FEW))
        assertTrue(page.delete() && page.mkdir())
        desk.lost(at(FEW), null)
        assertFalse(desk.kept.value)
        assertTrue(page.delete())
        page.writeBytes(before)
        assertEquals(listOf<PanelRecord>(lost(FEW)), written())
    }

    @Test
    fun withoutHisYesATapLeavesNothingBehind() {
        nextStart().tap(at(FEW))
        assertFalse(folder.exists())
        val desk = invited()
        desk.tap(at(FEW))
        desk.erase()
        assertEquals(emptyList(), written(), "erased with everything else")
        desk.tap(at(FEW))
        desk.forget()
        desk.tap(at(FEW))
        assertFalse(folder.exists())
    }

    /**
     * On the second evening the chats of the first one lie there already, and somebody may say tonight what was said
     * yesterday. Before the first new line nothing of tonight may be named, or the page tells of what he never saw.
     */
    @Test
    fun atTheStartOfAnEveningNoLineOfItIsNamed() {
        MiniPhone(Kept()).use { phone ->
            phone.playAll(FIRST_CHAT + HINT_AND_RIGHT_TIME + PICTURES_AND_SEARCH + PROOF_AND_PAGE)
            phone.act(Intent.StartEpisode(SECOND_EPISODE))
            val start = phone.seen.first { it.episode.episode == SECOND_EPISODE && it.status == SessionStatus.PLAYING }
            assertEquals(NOTHING, start.view.revealed, "nothing of tonight stands there yet")
            val tonight = MiniTitle.script(start.episode)
            val yesterday = MiniTitle.script(phone.seen.first().episode).ops.filterIsInstance<Op.Enter>()
            val (chat, said) =
                yesterday.firstNotNullOf { chat ->
                    start.view
                        .items(chat.context)
                        .filterIsInstance<Item.Bubble>()
                        .lastOrNull()
                        ?.let { chat to it }
                }
            val late = listOf(chat, Op.Say(said.from, said.body))
            val again = tonight.with(ops = tonight.ops.dropLast(late.size) + late)
            assertNull(ShownLine { again }.of(start))

            val desk = PanelDesk(folder, mark, ShownLine { again }) { clock }
            desk.agree(PanelYes(promise = ONE, counts = ONE, day = clock.day))
            desk.see(start)
            assertEquals(
                again.lineAt(NOTHING),
                desk.line.value,
                "a tap at the very start of an evening is a tap as well",
            )
            desk.leave()
            assertEquals(emptyList(), desk.page.value.records, "nobody is lost where nothing was said")
        }
    }

    private companion object {
        const val NOTHING = 0
        const val ONE = 1
        const val FEW = 3
        const val LATER = 5
        const val SECOND_EPISODE = 2
        const val SOME_DAY = 20_000
        const val DAY_MS = 24 * HOUR_MS
    }
}
