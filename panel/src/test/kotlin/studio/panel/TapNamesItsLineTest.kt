package studio.panel

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.seal.BuildMark
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a tap is worth depends on its place. Broken by S15: each of these holds a fault that no other test noticed. */
class TapNamesItsLineTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val mark = mark(ONE)
    private var clock = PanelNow(PanelDay(SOME_DAY), HOUR_MS)

    private fun mark(seed: Int) = BuildMark.create(ByteArray(BuildMark.LENGTH) { (it * seed).toByte() })

    private fun nextStart(who: BuildMark = mark) =
        PanelDesk(File(disk.root, "panel"), who, ShownLine(MiniTitle::script)) { clock }

    private fun invited(who: BuildMark = mark) =
        nextStart(who).apply { agree(PanelYes(promise = ONE, counts = ONE, day = clock.day)) }

    private fun at(
        line: Int,
        episode: Int = ONE,
    ) = PanelLine(season = ONE, episode, line, edition = ONE)

    /** The first evening of the practice title, picture by picture, with the operation that a tap names in each. */
    private fun taps(): List<Pair<SessionState, Op>> =
        MiniPhone(Kept()).use { phone ->
            phone.playAll(FIRST_CHAT)
            val script = MiniTitle.script(phone.state.episode)
            val desk = invited()
            phone.seen.mapNotNull { state ->
                desk.see(state)
                desk.line.value?.let { state to script.ops[it.line] }
            }
        }

    /** Between the last line and the question behind it nothing new is said, and still he is lost at the question. */
    @Test
    fun atAnOpenQuestionItIsTheQuestion() {
        val asked = taps().filter { (state, _) -> state.interaction != null }
        assertTrue(asked.isNotEmpty())
        for ((state, op) in asked) assertEquals(state.interaction?.index, (op as? Op.Ask)?.interaction, "$op")
    }

    /** What the narrator says stands in no chat, and it can lose him as well. */
    @Test
    fun whatIsToldOutsideEveryChatHasItsPlace() {
        var told = NOTHING
        for ((state, op) in taps().filter { (state, _) -> state.interaction == null }) {
            val script = MiniTitle.script(state.episode)
            val places = script.ops.filterIsInstance<Op.Enter>().map { it.context } + OpContext.InScene
            val newest = places.flatMap { state.view.items(it) }.maxByOrNull(Item::seq) as? Item.Narration ?: continue
            val own =
                when (op) {
                    is Op.Ask -> script.interactions[op.interaction].options.flatMap { it.outcome }
                    else -> listOf(op)
                }
            assertTrue(newest.beats in own.filterIsInstance<Op.Narrate>().map { it.beats }, "$op for ${newest.beats}")
            told++
        }
        assertTrue(told > NOTHING)
    }

    /** Every evening counts its lines from one. What he says tonight takes nothing away from last night. */
    @Test
    fun aTapTonightLeavesTheSameNumberOfLastNightAlone() {
        val desk = invited()
        desk.lost(at(FEW), LostWhy.WHO)
        val before = clock.day
        clock = PanelNow(PanelDay(SOME_DAY.inc()), clock.epochMs)
        desk.lost(at(FEW, episode = SECOND), null)
        val both =
            listOf<PanelRecord>(
                PanelRecord.Lost(at(FEW), before, LostWhy.WHO),
                PanelRecord.Lost(at(FEW, episode = SECOND), clock.day, null),
            )
        assertEquals(both, nextStart().page.value.records)
    }

    /** Two people, one phone. The app ends on the open tap of the one, and then the other comes in. */
    @Test
    fun theOpenTapOfOneIsNotWrittenDownForTheOther() {
        invited().tap(at(FEW), LostWhy.WHO)
        val other = invited(mark(FEW))
        assertEquals(emptyList(), other.page.value.records)
        other.lost(at(ONE), null)
        val his = listOf<PanelRecord>(PanelRecord.Lost(at(FEW), clock.day, LostWhy.WHO))
        assertEquals(his, nextStart().page.value.records)
    }

    private companion object {
        const val NOTHING = 0
        const val ONE = 1
        const val SECOND = 2
        const val FEW = 3
        const val SOME_DAY = 20_000
    }
}
