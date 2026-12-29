package studio.engine

import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.Timelines
import studio.engine.query.forgotten
import studio.engine.query.holdsPair
import studio.engine.query.holdsSilence
import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import studio.script.model.story.Gap
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
import studio.script.model.story.TimelineTable.Clock
import studio.script.model.story.TimelineTable.Fact
import studio.script.model.story.TimelineTable.Lane
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A guard is seen, a gate prints him seven minutes late, a camera three minutes early. The minutes are of one day. */
internal class TimelineAnswersTest {
    @Test
    fun aSilenceIsAnAnswerOnlyAsItStandsOnHisLine() {
        assertTrue(board.holdsSilence(minute(SEEN), minute(GATE), guard.id))
        assertTrue(board.holdsSilence(minute(SEEN), minute(GATE), lane = null))
        assertTrue(board.holdsSilence(minute(SEEN), minute(GATE - FAST), guard.id))
        assertFalse(board.holdsSilence(minute(SEEN), minute(GATE), car.id))
        assertFalse(board.holdsSilence(minute(SEEN), minute(HOME), guard.id))
        assertFalse(board.holdsSilence(minute(SEEN + ONE), minute(GATE), guard.id))
    }

    /** What the gate says true is not his to use before he has read that its clock is wrong. */
    @Test
    fun aClockHeHasNotReadAboutOpensNoSilence() {
        val before = board(knows = listOf(camera))
        assertTrue(before.holdsSilence(minute(SEEN), minute(GATE), guard.id))
        assertFalse(before.holdsSilence(minute(SEEN), minute(GATE - FAST), guard.id))
        assertEquals(emptyList(), before.forgotten(before.marked(), emptySet()) { it.until == minute(GATE - FAST) })
    }

    @Test
    fun aPairIsTwoThingsThatLieOnTheLine() {
        val (seen, gate) = board.entries.map { it.source }
        assertTrue(board.holdsPair(listOf(seen, gate)))
        assertTrue(board.holdsPair(listOf(gate, seen)))
        assertFalse(board.holdsPair(listOf(seen, seen)))
        assertFalse(board.holdsPair(listOf(seen)))
        assertFalse(board.holdsPair(listOf(seen, Target.Text("not kept"))))
        assertFalse(board.holdsPair(board.entries.map { it.source }))
    }

    @Test
    fun aMissNamesTheClockThatWouldHaveMadeItRight() {
        val gate = board.forgotten(board.marked(), emptySet()) { it.until == minute(GATE - FAST) }
        assertEquals(listOf(register), gate)
        assertEquals(
            emptyList(),
            board.forgotten(board.marked(), setOf(register.id)) { it.until == minute(GATE - FAST) },
        )
        assertEquals(emptyList(), board.forgotten(board.marked(), emptySet()) { it.at == minute(HOME) })
    }

    @Test
    fun twoClocksAreNamedOnlyWhenOneIsNotEnough() {
        val last = board.gaps().last()
        val both = board.forgotten(last, emptySet()) { it.minutes == HOME + SLOW - (GATE - FAST) }
        assertEquals(listOf(register, camera), both)
        assertEquals(listOf(camera), board.forgotten(last, emptySet()) { it.until == minute(HOME + SLOW) })
        assertEquals(
            listOf(camera),
            board.forgotten(last, setOf(register.id)) { it.minutes == HOME + SLOW - (GATE - FAST) },
        )
    }

    /** The ledger and the gate meet on one minute, and the order of the table decides which of them borders the silence. */
    @Test
    fun twoThingsOnOneMinuteDoNotHideTheClock() {
        val (seen, gate, home) = given
        val ledger = Fact(Target.Text("ledger"), guard.id, minute(GATE - FAST))
        for (order in listOf(listOf(seen, ledger, gate, home), listOf(seen, gate, ledger, home))) {
            val both = board(facts = order)
            val marked = both.gaps(setOf(camera.id)).single { it.at == minute(GATE) }
            val named = both.forgotten(marked, setOf(camera.id)) { it.at == minute(GATE - FAST) }
            assertEquals(listOf(register), named, "${order.map { it.source }}")
        }
    }

    /** Turning the clock may bring something between the two things. Then it is another silence and no help. */
    @Test
    fun aSilenceThatTheClockBreaksIsNotTheOneHeMarked() {
        val split = board(facts = given + Fact(Target.Text("dog"), guard.id, minute(SEEN - ONE), clock = camera.id))
        val marked = split.marked()
        assertEquals(emptyList(), split.forgotten(marked, emptySet()) { it.at == minute(SEEN - ONE + SLOW) })
    }

    private fun Timelines.Board.marked(): Gap = gaps().first { it.at == minute(SEEN) }
}

private const val ONE = 1
private const val SEEN = 1_260
private const val GATE = 1_289
private const val HOME = 1_330
private const val FAST = 7
private const val SLOW = 3
private val guard = Lane(LaneId("guard"), name = "Guard")
private val car = Lane(LaneId("car"), name = "White car")
private val register = Clock("register", "Gate register", -FAST)
private val camera = Clock("camera", "Camera", SLOW)
private val given =
    listOf(
        Fact(Target.Text("seen"), guard.id, minute(SEEN)),
        Fact(Target.Text("gate"), guard.id, minute(GATE), clock = register.id),
        Fact(Target.Text("home"), guard.id, minute(HOME), clock = camera.id),
        Fact(Target.Text("car"), car.id, minute(SEEN)),
    )
private val board = board()

private fun board(
    knows: List<Clock> = listOf(register, camera),
    facts: List<Fact> = given,
): Timelines.Board {
    val table = TimelineTable(listOf(guard, car), facts, listOf(register, camera))
    val entries = table.facts.map { Timelines.Entry(it, "", "") }
    return Timelines.Board(table, table.lanes.toPersistentList(), entries.toPersistentList(), knows.toPersistentList())
}

private fun minute(value: Int) = StoryInstant(value.toLong())
