package studio.engine.sitting

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.SceneStarts
import studio.engine.vm.Input
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PlaceId
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class RecordLinesTest {
    private val beats =
        listOf(
            "Rain on the glass.",
            "Chair: \"Did you lock the door?\"",
            "Nell: “I closed at six.” She looks at the door. “I always do.”",
            "Nell: she says nothing for a while.",
            "One thing is certain: \"closed\" is on the sign.",
        )
    private val ops =
        listOf(
            enter(desk),
            says(nell, "Early words.", "09:00"),
            Op.Sys(SysEvent("event", mapOf("text" to "All rise")), at("10:00")),
            says(chair, "Sit down.", "10:00"),
            Op.Sys(SysEvent("typing.start", mapOf("who" to "Nell"))),
            Op.Sys(SysEvent("presence.online", mapOf("who" to "Nell"))),
            says(nell, "I am here.", "10:00"),
            enter(direct),
            says(nell, "Do not ask me about the bag.", "10:01"),
            Op.Scene(PlaceId("hall"), beats, at("10:02")),
            Op.Say(nell, Body.Media("voice", seconds = SECONDS, transcript = "a hidden word"), at("10:02")),
            enter(desk),
            says(chair, "We rise.", "10:05"),
            says(nell, "Late words.", "10:06"),
            Op.Lock("End", true),
        )
    private val room = Room(ops)
    private val sitting = sitting(from = FIRST_ROW, until = AFTER)

    private fun lines(revealed: Int = room.world.seq) = recordLines(room.frame(revealed), sitting)

    @Test
    fun whatIsSaidIsWrittenInOrderAndNothingElseIs() {
        val said =
            listOf(
                chair to "Sit down.",
                nell to "I am here.",
                chair to "Did you lock the door?",
                nell to "I closed at six. I always do.",
                nell to "Voice note 0:12",
                chair to "We rise.",
            )
        assertEquals(said, lines().map { it.line.by to it.line.text })
        assertEquals(lines().map { it.seq }.sorted(), lines().map { it.seq })
    }

    @Test
    fun theTimeStandsInTheMarginOnlyWhereItChanges() {
        val times = listOf("10:00", null, "10:02", null, null, "10:05")
        assertEquals(times.map { it?.let(::at) }, lines().onPaper().map { it.at })
    }

    @Test
    fun aLineThatHasNotBeenRevealedIsNotKnown() {
        val whole = lines().map { it.line.text }
        for (revealed in NONE..room.world.seq) {
            val expected = lines().filter { it.seq <= revealed }.map { it.line.text }
            assertEquals(expected, lines(revealed).map { it.line.text })
        }
        val last = lines().last().seq
        assertEquals(whole.dropLast(ONE), lines(last.dec()).map { it.line.text })
    }

    @Test
    fun aSittingThatHasNotBegunHasNoLine() {
        assertTrue(lines(ONE).isEmpty())
        assertNull(room.frame(ONE).proceedings(sitting))
        assertNotNull(room.frame(FIRST_ROW).proceedings(sitting))
    }

    @Test
    fun aBeatIsWrittenAsSoonAsItHasFallen() {
        val row = lines().single { it.line.text.startsWith("Did") }.seq
        val before = room.frame(row.dec())
        val scene = SceneStarts(PlaceId("hall"), partialBeats = beats.take(TWO).toPersistentList())
        val frame = before.copy(director = before.director.copy(scene = scene))
        assertEquals("Did you lock the door?", recordLines(frame, sitting).last().line.text)
        assertFalse(assertNotNull(frame.proceedings(sitting)).over)
    }

    @Test
    fun equalWordsOfASkippedBranchAreNotTheSitting() {
        val answered = assertNotNull(FlagExpr.parse("ASKED").getOrNull())
        val options = listOf(OptionDef("One", flags = listOf(FlagId("ASKED"))), OptionDef("Two"))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Ask?", null, options)
        val branches =
            listOf(
                enter(desk),
                Op.Ask(NONE),
                Op.JumpUnless(answered, OTHER),
                says(chair, "Go on."),
                Op.Jump(END),
                says(chair, "Go on."),
                Op.Lock("End", true),
            )
        for ((option, expected) in listOf(NONE to ONE, ONE to NONE)) {
            val other = Room(branches, listOf(ask))
            other.play(Input.Choose(NONE, option))
            assertEquals(expected, recordLines(other.frame(), sitting(from = OTHER - TWO, until = OTHER)).size)
        }
    }

    @Test
    fun theSameWordsSaidAgainAfterwardsDoNotKeepTheSittingOpen() {
        val twice = Room(listOf(enter(desk), says(chair, "Go on."), says(chair, "Go on."), Op.Lock("End", true)))
        val last = assertNotNull(twice.frame(ONE).proceedings(sitting(from = ONE, until = TWO)))
        assertTrue(last.over)
        assertFalse(last.left)
    }

    @Test
    fun onlySomebodyWithASeatIsHeardInARoom() {
        val seats =
            room.world.cast
                .called(sitting.seats)
        assertNull(spoken("+44 001: \"closed\"", seats))
        assertNull(spoken("The sign: \"closed\"", seats))
        assertNull(spoken("Nell: closed", seats))
        assertNull(spoken("\"Nell: closed\"", seats))
        assertNull(spoken("Nell:", seats))
        val open = assertNotNull(spoken("Nell: \"I closed", seats))
        assertEquals(nell to "I closed", open.who to open.words)
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val SECONDS = 12
        const val FIRST_ROW = 2
        const val AFTER = 13
        const val OTHER = 5
        const val END = 6
    }
}
