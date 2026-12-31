package studio.engine.sitting

import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class SittingReaderTest {
    private val ops =
        listOf(
            enter(desk),
            says(nell, "Before the doors open.", "09:00"),
            Op.Sys(SysEvent("event", mapOf("text" to "All rise")), at("10:00")),
            says(chair, "Sit down.", "10:00"),
            says(nell, "I closed at six.", "10:01"),
            Op.Ask(EXHIBIT),
            says(chair, "Enough.", "10:05"),
            says(chair, "This is my order.", "10:06"),
            Op.Sys(SysEvent(StoryEvents.FACT_LEARNED, mapOf("id" to "a")), at("10:07")),
            Op.Ask(LATER),
            says(nell, "On the steps.", "10:20"),
            Op.Sys(SysEvent("event", mapOf("text" to "Rise again")), at("11:00")),
            says(chair, "Next.", "11:00"),
            Op.Lock("End", true),
        )
    private val degrees =
        listOf(
            Sitting.Degree("late", "Turned by a later reply.", flag(AFTER)),
            Sitting.Degree("won", "The paper is struck.", flag(SHOWN)),
            Sitting.Degree("lost", "The paper stands."),
        )
    private val first =
        sitting(FROM, UNTIL, listOf(Sitting.Move(line(WINDOW), MoveKind.EXHIBIT))).copy(
            degrees = degrees,
            floors =
                listOf(FIRST_LINE to nell, WINDOW to ash, ORDER to chair)
                    .map { (from, who) -> Sitting.Floor(line(from), who) },
        )
    private val sittings = mapOf("first" to first, "second" to sitting(AGAIN, END).copy(degrees = degrees))
    private val room = room()

    private fun room() = Room(ops, listOf(ask(SHOWN), ask(AFTER)), sittings = sittings)

    private fun SittingView.words() = record.lines.filter { it.mark == null }.map { it.text }

    private fun Room.answer(option: Int) = play(Input.Choose(assertNotNull(world.pending.interaction), option))

    /** How far the reveal has come when the row with these [words] is the last one on the screen. */
    private fun row(
        words: String,
        room: Room = this.room,
    ): Int =
        room.world.threads
            .getValue(desk)
            .items
            .last { words in it.toString() }
            .seq

    @Test
    fun thereIsNoSittingBeforeItsFirstInstruction() {
        assertNull(room.view(row("Before")))
        val begun = assertNotNull(room.view(row("All rise")))
        assertEquals(listOf("first", "First sitting"), listOf(begun.id, begun.name))
        assertTrue(begun.record.lines.isEmpty())
        assertNull(begun.speaker)
        assertNull(begun.floor)
    }

    @Test
    fun floorAndSpeakerFollowTheReveal() {
        room.answer(RIGHT)
        val seen =
            listOf("Sit down", "I closed", "Enough", "This is").map {
                val now = assertNotNull(room.view(row(it)))
                now.speaker to now.floor
            }
        assertEquals(listOf(chair to nell, nell to ash, chair to ash, chair to chair), seen)
    }

    /** The writer types the floors in any order. The story knows which of them came last. */
    @Test
    fun theFloorsMayStandInTheFileInAnyOrder() {
        val turned = mapOf("first" to first.copy(floors = first.floors.reversed()))
        val room = Room(ops, listOf(ask(SHOWN), ask(AFTER)), sittings = turned)
        room.answer(RIGHT)
        assertEquals(ash, assertNotNull(room.view(row("Enough", room))).floor)
    }

    @Test
    fun aWindowThatShutsTakesTheMoveAndNothingElse() {
        val open = assertNotNull(room.view())
        assertEquals(MoveKind.EXHIBIT to EXHIBIT, open.move?.let { it.kind to it.ask })
        assertEquals(ash, open.floor)
        room.answer(RIGHT)
        val closed = assertNotNull(room.view(row("I closed")))
        assertNull(closed.move)
        assertNull(closed.outcome)
        assertEquals(open.words(), closed.words())
        assertEquals(open.speaker to open.floor, closed.speaker to closed.floor)
    }

    @Test
    fun theOutcomeComesWithTheLastLineAndNotBefore() {
        for ((option, words) in listOf(RIGHT to "The paper is struck.", WRONG to "The paper stands.")) {
            val other = room()
            other.answer(option)
            val before = assertNotNull(other.view(row("This is", other).dec()))
            assertNull(before.outcome)
            assertEquals(
                "Enough.",
                before.record.lines
                    .last()
                    .text,
            )
            val done = assertNotNull(other.view())
            assertEquals(words, done.outcome)
            assertEquals(listOf("Enough.", "This is my order.", words), done.words().drop(FROM))
        }
    }

    @Test
    fun anAnswerAfterTheSittingDoesNotTurnItsOutcome() {
        room.answer(RIGHT)
        room.answer(RIGHT)
        assertTrue(FlagId(AFTER) in room.world.flags)
        assertEquals("The paper is struck.", room.view(row("This is"))?.outcome)
    }

    @Test
    fun betweenTwoSittingsThereIsNone() {
        room.answer(RIGHT)
        room.answer(RIGHT)
        // A silent fact comes first. Nobody sees it, so the outcome still stands there. His own next deed ends it.
        val silent = row("This is").inc()
        assertEquals("The paper is struck.", room.view(silent)?.outcome)
        assertNull(room.view(silent.inc()))
        assertNull(room.view(row("On the steps")))
        assertEquals("second", room.view(row("Rise again"))?.id)
        val lines = assertNotNull(room.view()).record.lines
        assertEquals(listOf("Next.", "Turned by a later reply."), lines.map { it.text })
    }

    @Test
    fun theReaderFollowsASessionAndReadsAFrameOnce() {
        (room.title to room.pack).sessionClock().use { time ->
            val session = time.director
            val reader = SittingReader(session)
            assertNull(reader.view(session.state.value))
            time.perform(Intent.Unlock())
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Focus(OpContext.InThread(desk)))
            val frame = session.state.value
            val view = assertNotNull(reader.view(frame))
            assertEquals(listOf("Sit down.", "I closed at six."), view.record.lines.map { it.text })
            assertSame(view, reader.view(frame))
            assertSame(view, reader.view(frame.copy(committedInputs = frame.committedInputs.inc())))
            time.perform(Intent.Play(Input.Choose(EXHIBIT, RIGHT)))
            assertEquals("The paper is struck.", reader.view(session.state.value)?.outcome)
        }
    }

    private fun flag(name: String) = assertNotNull(FlagExpr.parse(name).getOrNull())

    private fun ask(flag: String): InteractionDef {
        val options = listOf(OptionDef("One", flags = listOf(FlagId(flag))), OptionDef("Two"))
        return InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Which?", null, options)
    }

    private companion object {
        const val EXHIBIT = 0
        const val LATER = 1
        const val RIGHT = 0
        const val WRONG = 1
        const val SHOWN = "SHOWN"
        const val AFTER = "AFTER"
        const val FROM = 2
        const val FIRST_LINE = 3
        const val WINDOW = 5
        const val ORDER = 7
        const val UNTIL = 8
        const val AGAIN = 11
        const val END = 14
    }
}
