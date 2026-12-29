package studio.desk

import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import studio.sim.DeskBook
import studio.sim.DeskRun
import studio.sim.DeskSide
import studio.sim.SimStudio
import studio.testkit.Fixtures
import java.util.concurrent.CountDownLatch
import kotlin.test.assertContains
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
        val book = book(1)
        val run = book.run
        DeskClient(book).use { desk ->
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
        val book = book(1)
        val run = book.run
        DeskClient(book).use { desk ->
            val opening = desk.state()
            repeat(FEW) { desk.hand("answer/0") }
            val far = desk.state()
            val road = run.frame.journal
            assertEquals(FEW, road.size)
            repeat(FEW) { desk.hand("back") }
            assertEquals(opening.at(NONE), desk.state().at(NONE))
            repeat(FEW.inc()) { desk.hand("forth") }
            assertEquals(far.at(NONE), desk.state().at(NONE))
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

    /** Two windows show one desk, and a hand can be quicker than the page. What was meant for one question answers no other. */
    @Test
    fun aHandThatSawAnotherPlaceIsNotPlayed() {
        val book = book(1)
        val run = book.run
        DeskClient(book).use { desk ->
            val first = desk.state().talk
            assertContains(desk.send("GET", "state").body(), "\"turn\":${first.turn}")
            repeat(2) { desk.press("answer/0", seen = first.turn) }
            assertEquals(DeskRobot.MOVED, desk.settled().message)
            assertEquals(1, run.frame.journal.size)
            val now = desk.state()
            for (hand in listOf("answer/0", "flag/0", "write", "undo")) {
                assertEquals(now.copy(message = DeskRobot.MOVED), desk.hand(hand, seen = first.turn), hand)
            }
            desk.send("POST", "answer/0")
            assertEquals(DeskRobot.MOVED, desk.settled().message, "A hand has to say what it saw")
            assertEquals("", desk.hand("answer/0", seen = now.talk.turn).message)
            assertEquals(2, run.frame.journal.size)
            repeat(2) { desk.press("back", seen = first.turn) }
            assertEquals(first.rows, desk.settled().talk.rows, "Back is back from anywhere")
        }
    }

    @Test
    fun aFlagThatCutsTheRoadSaysWhereAndTheNextClickBringsItBack() {
        val book = assertNotNull(studio.desk("big", 1).getOrNull())
        DeskClient(book).use { desk ->
            val flag = book.run.flags.indexOfFirst { it.value == "Q01B" }
            val before = desk.hand("go/1236")
            val cut = desk.hand("flag/$flag")
            val line =
                cut.lines.script
                    .single { it.look == Look.NOW }
                    .mark
            assertEquals("With this flag the road ends at line $line. Flip it back and the desk returns", cut.message)
            assertTrue(line.toInt() < 1237, line)
            val again = desk.hand("flag/$flag")
            assertEquals(before.at(NONE), again.at(NONE))
        }
    }

    @Test
    fun aClickOnAFlagForcesItAndChangesWhichLinesHaveARoad() {
        val book = book(2)
        val run = book.run
        DeskClient(book).use { desk ->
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
        val book = book(1)
        val run = book.run
        DeskClient(book).use { desk ->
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
        DeskClient(book(1)).use { desk ->
            repeat(LONG) { desk.hand("answer/0") }
            val view = desk.state()
            assertEquals("The episode has ended", view.talk.question)
            assertEquals(emptyList(), view.lines.answers)
            assertEquals(listOf("P01", "P02", "P03"), view.lines.pins.map { it.mark })
        }

    /** The robot is held in the middle of its work, and the desk still answers and takes the next hand. */
    @Test
    fun theDeskGoesOnWhileTheRobotIsBusy() {
        val book = book(1)
        val run = book.run
        DeskClient(book).use { desk ->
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
        val book = book(1)
        val run = book.run
        DeskClient(book).use { desk ->
            desk.robot.hand { error("No such place") }
            assertEquals("${DeskRobot.FAULT}: No such place", desk.settled().message)
            assertEquals("", desk.hand("answer/0").message)
            assertEquals(1, run.frame.journal.size)
        }
    }

    /** Whatever else a view holds, its turn goes on. */
    private fun DeskView.at(turn: Int) = copy(talk = talk.copy(turn = turn))

    private fun book(episode: Int): DeskBook = assertNotNull(studio.desk("mini", episode).getOrNull())

    private companion object {
        const val NONE = 0
        const val FEW = 3
        const val LONG = 60
    }
}
