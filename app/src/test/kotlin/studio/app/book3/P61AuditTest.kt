package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties.Text
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OpContext
import studio.script.model.words.P61Words
import studio.ui.testkit.audit.readAloud
import kotlin.test.assertTrue

private const val PAPERS = "evidence"
private const val GLOVE = "One glove"
private const val BOOK = "Gate book"
private const val SOUP = "It was soup day"

/** Settling so many times takes six seconds. */
private const val LONGEST = 10
private const val TO_BEA = "Bea, 18:24: Tomorrow at the weighbridge, quarter past seven. When the last lorry has gone."

/** Every new screen of Phase 61 in the real phone, and its three puzzles, solved by somebody who only listens. */
@Suppress("MagicNumber") // Numbers of the questions in the three episodes of the fixture.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class P61AuditTest {
    private val told = Evening("p61", reports = "phase-61")
    private val bag = Evening("p61", episode = 2, reports = "phase-61")

    /** With the lie told to the friend who is read, and to the other one. */
    private val heard = night(quiet = 1)
    private val unheard = night(quiet = 0)

    private fun night(quiet: Int) = Evening("p61", 3, quiet, "phase-61", setOf("IVO_PAID", "NAMED"))

    /** The coach shows the gesture once, in one whole line, and goes. Only then the page is his. */
    private fun EveningPhone.mine() {
        press(words.text(P61Words.LEAK_OPEN))
        val coach = words.text(P61Words.LEAK_COACH)
        val lines = mutableListOf<TextLayoutResult>()
        val shown =
            nodes().single { node ->
                coach in
                    node.config
                        .getOrNull(Text)
                        .orEmpty()
                        .map { it.text }
            }
        check(shown.config[SemanticsActions.GetTextLayoutResult].action?.invoke(lines) == true)
        val seen = lines.single().run { layoutInput.text.text.take(getLineEnd(0)) }
        check(seen == coach) { "The coach is cut: $seen" }
        repeat(LONGEST) { if (coach in said()) settle() }
        check(coach !in said()) { "The coach stays" }
    }

    /**
     * The bar over a page cuts a long question until somebody touches it, and says it whole. That is the shell's.
     * With a short one the page alone is measured.
     */
    private fun brief(pack: EpisodePack): EpisodePack {
        val asked =
            pack.interactions.map {
                it.run { InteractionDef(present, tool, resolve, "When?", anchor, options, closesAt) }
            }
        return pack.run { EpisodePack(header, ops, asked, pages, pins, places, assets, direction, infoPages) }
    }

    /** The button of a tile says its number, and the name of the thing comes right after it. */
    private fun EveningPhone.glove() {
        val said = said()
        press(said[said.indexOfFirst { GLOVE in it }.dec()])
    }

    @Test
    fun theStripAndTheFaces() =
        inspect(Page("strip", Place(3, thread = null, evening = told), LexKeys.DECISION_CONFIRM) { mine() })

    @Test
    fun theStripOnTheWrongMessage() =
        inspect(
            Page("laid", Place(3, thread = null, evening = told), P61Words.LEAK_NOTHING) {
                mine()
                press(TO_BEA)
                down()
            },
        )

    @Test
    fun theLabelUnderTheThing() =
        inspect(
            Page("label", Place(0, thread = null, PAPERS, bag, ::brief), P61Words.PAPER_UNREAD) {
                leave()
                glove()
                down()
            },
        )

    @Test
    fun theBookOfTheGate() =
        inspect(
            Page("book", Place(2, thread = null, "files", heard, ::brief)) {
                leave()
                press(reach(BOOK))
            },
        )

    @Test
    fun whomIAlsoWroteTo() =
        inspect(
            Page("also", Place(3, thread = "ivo", evening = told), P61Words.ALSO_TOLD) {
                leave()
                toTheEnd()
                hold(reach("Half past six"))
                press(words.text(LexKeys.LIVE_MENU_INFO))
            },
        )

    /** Only what is read out, and only buttons that say their name. */
    private fun EveningPhone.hears(): List<String> = screen.readAloud()

    private fun EveningPhone.hasHeard(
        thread: String,
        ending: String,
    ) {
        val rows = state.view.items(OpContext.InThread(ThreadId(thread)))
        assertTrue(rows.any { ending in it.toString() }, "$rows")
    }

    private fun at(
        place: Place,
        listen: EveningPhone.() -> Unit,
    ) = EveningPhone("en", place.evening).use { phone ->
        phone.until(place.question)
        phone.show(place.thread, dark = false, place.app)
        phone.listen()
    }

    /** His sentence, laid on each of mine. Where both say the same, he takes the name at the front. */
    @Test
    fun whoHadThatSentenceFromMe() =
        at(Place(3, thread = null, evening = told)) {
            press("My messages")
            val mine = hears().filter { line -> CHAT_LINE.matches(line) && !line.startsWith("Odell") }
            val both =
                mine.filter { line ->
                    press(line)
                    hears().any { it.startsWith(line) && "In both: " in it }
                }
            press(both.single().substringBefore(","))
            press("Confirm")
            hasHeard("odell", "just below his four twenties")
        }

    /** Every line says who had it and until when. The next one begins later. */
    @Test
    fun whenNobodyHadTheBag() =
        at(Place(0, thread = null, evening = bag)) {
            press("CLOCK")
            val lines = hears().windowed(3).filter { (_, day, time) -> DAY.matches(day) && TIME.matches(time) }
            val gap = lines.zipWithNext().single { (one, next) -> one.first().substringAfterLast(" · ") != next.last() }
            press(gap.first.last())
            press(gap.second.last())
            hasHeard("harm", SOUP)
        }

    /** The same on the label, which hangs under the glove. */
    @Test
    fun whenNobodyHadTheBagOnItsLabel() =
        at(Place(0, thread = null, PAPERS, bag)) {
            leave()
            glove()
            val hands = hears().mapNotNull(HAND::matchEntire).map { it.groupValues }
            val gap = hands.zipWithNext().single { (one, next) -> one[2] != next[1] }
            press("Between ${gap.first[1]} and ${gap.second[1]}")
            press("Use as answer")
            press("Confirm")
            hasHeard("harm", SOUP)
        }

    /** Somebody saw the man of the gate elsewhere, and the page of that message says when. */
    private fun throughTheGate(
        place: Place,
        words: String,
        ship: String,
    ) = at(place) {
        leave()
        toTheEnd()
        hold(reach(words))
        press("Message info")
        val seen = hears().single { it.startsWith("Sent ") }.substringAfterLast(" · ")
        leave()
        press("Back")
        press(checkNotNull(state.interaction).prompt)
        press("CLOCK")
        val hour = seen.substringBefore(":").toInt()
        for (time in listOf(hour, hour.inc())) press(reach("0$time:00"))
        hasHeard("harm", ship)
    }

    @Test
    fun whereTheLieWasHeard() = throughTheGate(Place(2, "odell", evening = heard), "there is Pell", "Skarn")

    @Test
    fun whereItWasNot() = throughTheGate(Place(3, "harm", evening = unheard), "Pell is first in the queue", "Holm")

    private companion object {
        val CHAT_LINE = Regex("[^,]+, \\d\\d:\\d\\d: .+")
        val DAY = Regex("\\d+ \\p{L}+ \\d+")
        val TIME = Regex("\\d\\d:\\d\\d")
        val HAND = Regex(".*, (\\d\\d:\\d\\d), .*Until: (.+)")
    }
}
