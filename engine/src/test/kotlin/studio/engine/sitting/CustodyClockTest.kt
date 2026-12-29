package studio.engine.sitting

import studio.engine.vm.Input
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.story.Sitting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class CustodyClockTest {
    private val options = listOf(OptionDef("One"), OptionDef("Two"))
    private val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Which?", null, options)
    private val room = room(custody)

    private fun room(custody: Sitting.Custody) =
        Room(
            listOf(
                enter(desk),
                says(chair, "Where were you?", "22:30", LEAP),
                says(nell, "At home."),
                says(chair, "All night?", "23:50", LEAP),
                Op.Ask(ASK),
                enter(direct),
                says(nell, "It is past midnight.", "00:10"),
                enter(desk),
                says(chair, "I am still here.", "00:20"),
                Op.Sys(SysEvent("event", mapOf("text" to "The door opens")), at("06:00")),
                says(nell, "I am going.", "06:00"),
                Op.Lock("End", true),
            ),
            listOf(ask),
            sittings = mapOf("first" to sitting(FIRST, END).copy(custody = custody)),
        )

    private fun view(revealed: Int) = assertNotNull(SittingBook(room.pack).view(room.frame(revealed)))

    private fun left(revealed: Int) = view(revealed).custody?.left

    private fun texts(revealed: Int = room.world.seq) = view(revealed).record.lines.map { it.text }

    private fun answer() = room.play(Input.Choose(ASK, ASK))

    @Test
    fun theHoursRunWithTheRevealedClockOverMidnightAndTheEndOfAMonth() {
        val before = listOf(EVENING, EVENING, LATE)
        assertEquals(before, (FIRST..room.world.seq).map(::left))
        answer()
        // The choice is a row of its own and takes no time.
        assertEquals(before + LATE + List(AFTER) { NONE }, (FIRST..room.world.seq).map(::left))
        assertEquals(at("00:10"), view(FIRST).custody?.until)
    }

    @Test
    fun theyDoNotBeginBeforeTheirFirstMinute() {
        val early = custody.at(at("07:00", LEAP))
        assertEquals(custody.at(null).left, early.left)
        assertEquals(WHOLE, early.left)
    }

    @Test
    fun theHourIsOneLineBeforeWhatFollowsIt() {
        val before = listOf("Where were you?", "At home.", "All night?")
        assertEquals(before, texts())
        answer()
        val midnight = room.world.seq - AFTER + FIRST
        val whole = before + listOf(OVER, "I am still here.", "I am going.")
        assertEquals(whole, texts())
        assertEquals(before + OVER, texts(midnight))
        val line = view(midnight).record.lines.last()
        assertEquals(at("00:10"), line.at)
        assertNull(line.by)
    }

    @Test
    fun theLineSpokenAtThatVeryMinuteComesAfterTheHour() {
        val other = room(custody.copy(until = at("00:20")))
        other.play(Input.Choose(ASK, ASK))
        val lines = assertNotNull(SittingBook(other.pack).view(other.frame())).record.lines.map { it.text }
        assertEquals(listOf(OVER, "I am still here."), lines.dropWhile { it != OVER }.dropLast(FIRST))
    }

    @Test
    fun itIsStillOneLineAfterARebuild() {
        answer()
        val before = texts()
        room.rebuild()
        assertEquals(before, texts())
        assertEquals(FIRST, before.count { it == OVER })
    }

    private companion object {
        const val LEAP = "29 Feb 2028"
        const val OVER = "The hours allowed are over."
        const val ASK = 0
        const val FIRST = 1
        const val END = 11

        // From 22:30 and from 23:50 to ten past midnight, the rows after it, and from 08:00.
        const val EVENING = 100
        const val LATE = 20
        const val NONE = 0
        const val AFTER = 4
        const val WHOLE = 970
        val custody = Sitting.Custody(nell, at("08:00", LEAP), at("00:10"))
    }
}
