package studio.desk

import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import studio.sim.DeskRun
import studio.sim.DeskSide
import studio.sim.SimStudio
import studio.testkit.Fixtures
import java.util.concurrent.CountDownLatch
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What the page is given to show, and what comes of each hand. */
@Suppress("MagicNumber")
internal class DeskPageTest {
    /** A desk that freezes is a failed test and not a test that never ends. */
    @get:Rule val limit: Timeout = Timeout.seconds(60)

    private val studio = SimStudio(Fixtures.repoRoot())

    @Test
    fun theOpeningShowsItsLineItsNotesAndItsAnswers() =
        at("? What do") { view ->
            assertEquals("What do you do with the receipt?", view.talk.question)
            assertTrue(view.talk.rows.all { it.side == DeskSide.NOTE })
            assertEquals(listOf("Save the time", "Leave it in the tray"), view.lines.answers.map { it.text })
            assertEquals(listOf("1", "2"), view.lines.answers.map { it.mark })
            assertEquals(listOf(Line("A warm receipt", "P01", Look.SEEN)), view.lines.pins)
            assertTrue(view.lines.flags.all { it.mark == "off" && it.look == Look.REST }, "${view.lines.flags}")
        }

    @Test
    fun theClockShowsTheChatOfNellAndItsTwoAnswers() =
        at("? CLOCK") { view ->
            assertEquals("Nell", view.talk.place)
            assertEquals(listOf("23.58", "23.48", "Something else"), view.lines.answers.map { it.text })
            assertTrue(Row(DeskSide.YOU, "Did you see them?", null, "23:50") in view.talk.rows)
            assertTrue(Row(DeskSide.THEM, "Blue · like yours.", null, "23:50") in view.talk.rows)
            assertEquals(listOf("P01", "P02"), view.lines.pins.map { it.mark })
        }

    @Test
    fun theProofOffersEveryPaperInHand() =
        at("? Show the link") { view ->
            assertEquals("+44 001", view.talk.place)
            assertEquals(
                listOf("Receipt", "Clock photo", "The old exchange", "Not now"),
                view.lines.answers.map { it.text },
            )
            assertEquals(listOf("P01", "P02", "P03"), view.lines.pins.map { it.mark })
        }

    /** Goes to the line that begins so with one click, and looks at how the script stands there. */
    private fun at(
        start: String,
        look: (DeskView) -> Unit,
    ) {
        val run = run(1)
        DeskClient(run).use { desk ->
            val line = run.script.indexOfFirst { it.startsWith(start) }
            val view = desk.hand("go/$line")
            val script = view.lines.script
            assertEquals(run.script, script.map { it.text })
            assertEquals(List(script.size) { "${it.inc()}" }, script.map { it.mark })
            assertEquals(listOf(line), script.indices.filter { script[it].look == Look.NOW })
            assertTrue(
                script.drop(line.inc()).all { it.look == Look.REST },
                "Nothing below line ${line.inc()} has played",
            )
            assertEquals(Look.NEW, script[line.dec()].look)
            look(view)
        }
    }

    @Test
    fun backTakesAMoveBackAndForthPlaysItAgainUntilAnotherAnswerIsGiven() {
        val run = run(1)
        DeskClient(run).use { desk ->
            val opening = desk.state()
            repeat(FEW) { desk.hand("answer/0") }
            val far = desk.state()
            val road = run.frame.journal
            assertEquals(FEW, road.size)
            repeat(FEW) { desk.hand("back") }
            assertEquals(opening, desk.state())
            repeat(FEW.inc()) { desk.hand("forth") }
            assertEquals(far, desk.state())
            assertEquals(road, run.frame.journal)

            repeat(FEW) { desk.hand("back") }
            desk.hand("answer/1")
            desk.hand("forth")
            assertEquals(1, run.frame.journal.size, "The old road does not follow another answer")
            assertNotEquals(road.first(), run.frame.journal.single())
            for (nothing in listOf("answer/8", "answer/-1", "flag/99")) desk.hand(nothing)
            assertEquals(1, run.frame.journal.size, "There is no ninth answer")
        }
    }

    @Test
    fun aClickOnAFlagForcesItAndChangesWhichLinesHaveARoad() {
        val run = run(2)
        DeskClient(run).use { desk ->
            val flag = run.flags.indexOfFirst { it.value == "KEPT" }
            val before = dead(desk, run)
            val was = desk.state().lines.flags[flag]
            val now = desk.hand("flag/$flag").lines.flags[flag]
            assertTrue(now.mark != was.mark && now.text == "KEPT · by hand", "$now")
            assertNotEquals(before, dead(desk, run))
            assertEquals(was, desk.hand("flag/$flag").lines.flags[flag])
            assertEquals(before, dead(desk, run))
        }
    }

    /** Lines of the script that no road leads to, as the desk says it. */
    private fun dead(
        desk: DeskClient,
        run: DeskRun,
    ): List<Int> =
        run.script.indices.filter { line ->
            desk.hand("go/$line").message == "No road leads to line ${line.inc()}"
        }

    @Test
    fun aFlagThatAnAnswerSetsCannotBeForcedOffAndTheDeskSaysSo() {
        val run = run(1)
        DeskClient(run).use { desk ->
            desk.hand("answer/0")
            val flag = run.flags.indexOfFirst { it in run.frame.step.world.flags }
            val view = desk.hand("flag/$flag")
            assertEquals("on", view.lines.flags[flag].mark)
            assertTrue(run.flags[flag].value in view.message, view.message)
            assertEquals("", desk.hand("back").message)
        }
    }

    @Test
    fun atTheEndNothingIsOfferedAndEveryPaperIsThere() =
        DeskClient(run(1)).use { desk ->
            repeat(LONG) { desk.hand("answer/0") }
            val view = desk.state()
            assertEquals("The episode has ended", view.talk.question)
            assertEquals(emptyList(), view.lines.answers)
            assertEquals(listOf("P01", "P02", "P03"), view.lines.pins.map { it.mark })
        }

    /** The robot is held in the middle of its work, and the desk still answers and takes the next hand. */
    @Test
    fun theDeskGoesOnWhileTheRobotIsBusy() {
        val run = run(1)
        DeskClient(run).use { desk ->
            val held = CountDownLatch(1)
            val opening = desk.state()
            desk.robot.hand {
                held.await()
                view()
            }
            val busy = desk.press("go/${run.script.lastIndex}")
            assertTrue(busy.busy && "Looking for a road" in busy.message, busy.message)
            assertEquals(opening.lines, busy.lines, "The last view stays")
            assertEquals(200, desk.send("GET", "").statusCode())
            desk.press("back")
            held.countDown()
            assertEquals("", desk.settled().message)
        }
    }

    @Test
    fun whenTheRobotBreaksTheDeskSaysSoAndLivesOn() {
        val run = run(1)
        DeskClient(run).use { desk ->
            desk.robot.hand { error("No such place") }
            assertEquals("${DeskRobot.FAULT}: No such place", desk.settled().message)
            assertEquals("", desk.hand("answer/0").message)
            assertEquals(1, run.frame.journal.size)
        }
    }

    private fun run(episode: Int): DeskRun = assertNotNull(studio.desk("mini", episode))

    private companion object {
        const val FEW = 3
        const val LONG = 60
    }
}
