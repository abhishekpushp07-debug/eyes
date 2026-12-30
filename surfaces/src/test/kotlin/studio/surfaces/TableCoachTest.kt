package studio.surfaces

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.surfaces.coach.GestureCoach
import studio.surfaces.coach.showOnce
import studio.surfaces.hearing.PULL_UP
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A paper is pulled up from the table. He is shown that once, at the first question that waits for one, and never again. */
@Suppress("MagicNumber") // Sizes of the letters and moments of one evening.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TableCoachTest {
    private val exhibit = paperQuestion(vanLine)
    private val pair = chainQuestion(setOf(vanLine, Target.File(ticket)))
    private val plain = HearingQuestion(plainQuestion())

    /** When nothing should move, words say it, as long as somebody needs to read them. */
    @Test
    fun theFirstQuestionShowsItAndTheSecondDoesNot() =
        inTheRoom(exhibit, exhibit, plain, coached = true) {
            assertTrue(PULL in labels(), "${labels()}")
            assertEquals(listOf("exhibit"), known())
            screen.advance(A_GLANCE)
            assertTrue(PULL in labels(), "Nobody reads that fast")
            screen.advance(READ)
            assertFalse(PULL in labels())
            lay(GATE_BOOK, VAN)
            assertEquals(1, asked)
            assertFalse(PULL in labels(), "He knows it")
        }

    /** The writer leaves the paper open beside a question in words. */
    @Test
    fun aPaperBesideAQuestionInWordsShowsItToo() =
        inTheRoom(beside(exhibit.move), plain, coached = true) {
            assertEquals(1, asked)
            assertTrue(PULL in labels())
            assertEquals(listOf("exhibit"), known())
        }

    /** The settings, a kill or tomorrow: the phone makes the room anew, and the save knows that he has seen it. */
    @Test
    fun aSavedEveningDoesNotShowItAgainWhateverIsAsked() =
        inTheRoom(pair, exhibit, plain, coached = true) {
            assertTrue(PULL in labels())
            assertEquals(listOf("chain"), known())
            plugin = plugin(coached = true)
            assertFalse(PULL in labels(), "The same question after the settings")
            lay(GATE_BOOK, VAN)
            lay(TICKET)
            assertEquals(1, asked)
            assertFalse(PULL in labels(), "Another kind of question over the same table")
        }

    @Test
    fun aTitleWithoutACoachShowsNothing() =
        inTheRoom(exhibit, coached = false) {
            assertFalse(PULL in labels())
            assertEquals(emptyList(), known())
        }

    /** Nobody looks at his papers while the witness draws breath. */
    @Test
    fun notWhileSomebodyDrawsBreath() =
        inTheRoom(beside(move = null), breath, plain, coached = true) {
            assertTrue(words("hearing.breath.object") in labels(), "${labels()}")
            assertFalse(PULL in labels())
            hearing.choose(FIRST)
            assertTrue(PULL in labels(), "${labels()}")
        }

    /** A question of the phone lies over his table. */
    @Test
    fun notWhileHisTableIsCovered() =
        inTheRoom(exhibit, coached = false) {
            covered = true
            plugin = plugin(coached = true)
            assertFalse(PULL in labels())
            assertEquals(emptyList(), known())
            covered = false
            assertTrue(PULL in labels())
        }

    /** Whoever has pulled one up by himself is not told how. */
    @Test
    fun notWithAPaperInHisHandAndNotAfterIt() =
        inTheRoom(plain, exhibit, coached = true) {
            press(GATE_BOOK)
            hearing.choose(FIRST)
            assertEquals(1, asked)
            assertFalse(PULL in labels())
            press(words("hearing.paper.back"))
            assertFalse(PULL in labels())
            assertEquals(emptyList(), known())
        }

    /** A finger comes up from the first paper on his table. What differs from the same room without a coach is the finger. */
    @Test
    fun aFingerPullsThePaperUp() {
        val moments = listOf(EARLY, LATER, LONG_OVER)
        val (with, without) =
            listOf(true, false).map { coached ->
                val seen = mutableListOf<Bitmap>()
                inTheRoom(exhibit, coached = coached, still = false) {
                    for (ms in moments) {
                        screen.advance(ms)
                        seen += screen.picture()
                    }
                    assertFalse(PULL in labels(), "A finger needs no words")
                }
                seen
            }
        val fingers = with.zip(without).map { (one, other) -> one.unlike(other) }
        assertTrue(fingers.last().isEmpty(), "It goes away by itself")
        val (low, high) = fingers.map { rows -> rows.average() }
        val tall = ShotConfig.PhoneTall.heightDp
        assertTrue(low > tall * TABLE_BEGINS, "It begins on his papers: $low")
        assertTrue(high < low - THUMB, "It goes up: $low, $high")
    }

    /** It is no page of its own: his first touch pulls the paper up, and the finger is gone. */
    @Test
    fun hisTouchGoesThroughIt() {
        for (still in listOf(true, false)) {
            inTheRoom(exhibit, coached = true, still = still) {
                assertEquals(listOf("exhibit"), known())
                val sheet = button(GATE_BOOK).boundsInRoot
                screen.touch(sheet.center)
                screen.advance(EARLY)
                assertTrue(LAY in labels(), "${labels()}")
                assertFalse(PULL in labels())
            }
        }
    }

    /** Whole on the narrow phone, with the letters of somebody who needs the largest. */
    @Test
    fun theWordsHaveTheirRoomInEveryLanguage() {
        for (words in HearingWords.entries) {
            val said = words.lexicon.text(PULL_UP.caption)
            spokenScreen({
                hearingDesk(words) {
                    smallPhone(letters = 2f) {
                        Box(Modifier.fillMaxSize(), Alignment.TopCenter) {
                            GestureCoach<String>().showOnce("table", FIRST, PULL_UP) {}
                        }
                    }
                }
            }) {
                val laid = mutableListOf<TextLayoutResult>()
                val line = nodes().single { it.label == said }
                val read = line.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
                assertEquals(true, read?.invoke(laid))
                val (paper, size) = laid.single().run { multiParagraph to size }
                val rows = (0 until paper.lineCount).map { paper.getLineRight(it) - paper.getLineLeft(it) }
                assertFalse(paper.didExceedMaxLines, "'$said' is cut")
                assertTrue(paper.height <= size.height && rows.all { it <= size.width }, "'$said' is cut: $rows, $size")
            }
        }
    }

    private fun RoomHands.known() =
        hearing
            .also { it.settle() }
            .state.viewState.coached
            .toList()

    private fun RoomHands.lay(
        paper: String,
        line: String? = null,
    ) {
        press(paper)
        if (line != null) press(line)
        press(LAY)
        answer()
    }

    /** The paper that stays open beside what is asked after it. */
    private fun beside(move: Sitting.MoveKind?) = with(exhibit) { HearingQuestion(def, move, note, closes = NEVER) }

    /** The rows in which two pictures differ. */
    private fun Bitmap.unlike(other: Bitmap): List<Int> =
        (0 until height).filter { y -> (0 until width).any { x -> getPixel(x, y) != other.getPixel(x, y) } }

    private companion object {
        const val FIRST = 0
        const val NEVER = 9
        const val A_GLANCE = 1_300L
        const val READ = 2_500L
        const val EARLY = 100L
        const val LATER = 500L
        const val LONG_OVER = 1_500L
        const val TABLE_BEGINS = 0.8f
        const val THUMB = 48
        const val VAN = "21:12, in, one van"
        val PULL = words("hearing.table.pull")
        val breath =
            HearingQuestion(
                InteractionDef(
                    Presentation.TOOL,
                    "objection",
                    Resolution.COMMIT,
                    "Do you let her answer?",
                    null,
                    listOf(OptionDef("Object"), OptionDef("Let her")),
                ),
                Sitting.MoveKind.OBJECTION,
                JsonObject(mapOf("onTimeout" to JsonPrimitive(1))),
            )
    }
}
