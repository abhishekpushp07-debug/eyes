package studio.surfaces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.RecordAside
import studio.surfaces.hearing.RecordPen
import studio.surfaces.hearing.RecordRow
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.TypingPace
import studio.surfaces.hearing.recordPage
import studio.ui.kit.StudioTheme
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Numbers of lines and letters, counted by hand.
internal class RecordPageTest {
    @Test
    fun aTypedLineRecomposesNothingButItself() {
        val page = Page(lines.size)
        page.play {
            nodes()
            val coming =
                page.traced {
                    page.say(SPOKEN)
                    advance(FRAME)
                }
            assertEquals(1, coming.count { it.startsWith(LINE) }, "$coming")
            assertTrue(coming.any { it.startsWith(PAGE) }, "$coming")
            advance(FOLLOWING)
            val typing =
                page.traced {
                    advance(SPOKEN / 4)
                    val typed = page.typed()
                    advance(FRAME)
                    assertTrue(typed in 1 until WORDS.length && page.typed() >= typed)
                }
            assertEquals(emptyList(), typing)
            advance(SPOKEN)
            assertEquals(WORDS.length, page.typed())
        }
    }

    @Test
    fun aLineStillToComeIsNotWritten() {
        val pen = RecordPen(1)
        assertEquals(listOf(true, false), listOf(1, 2).map(pen::isWritten))
    }

    @Test
    fun theFirstTouchFinishesTheLineAndTheSecondTakesIt() {
        val page = Page(1)
        page.play {
            page.say(SPOKEN)
            val line = nodes().single { it.selectable && it.description.startsWith("Line 2.") }
            line.activate()
            assertEquals(WORDS.length, page.typed())
            assertEquals(null, page.held)
            line.activate()
            assertEquals(page.rows.last().number, page.held)
            assertTrue(nodes().single { it.chosen }.description.contains(WORDS))
        }
    }

    @Test
    fun scrollingBackStopsTheFollowingAndTheLastLineBringsItBack() {
        val page = Page(MANY)
        page.play {
            assertTrue(sees(MANY))
            val scrolled = page.traced { scroll(-BACK) }
            assertTrue(scrolled.none { it.startsWith(PAGE) }, "$scrolled")
            page.say()
            assertTrue(!sees(MANY) && !sees(MANY + 1))
            pick(HearingWords.ENGLISH.lexicon.text("hearing.record.latest"))
            assertTrue(sees(MANY + 1))
            page.say()
            assertTrue(sees(MANY + 2))
        }
    }

    @Test
    fun aSpeakerBreathesAtACommaAndRestsAfterASentence() {
        val plain = TypingPace("aaaaaa", SPOKEN)
        val broken = TypingPace("a, a. aaa", SPOKEN)
        assertEquals(listOf(0, 3, 6), listOf(0L, SPOKEN / 2, SPOKEN).map(plain::letters))
        val moments = (0..SPOKEN).groupingBy(broken::letters).eachCount()
        val letter = moments.getValue(1 + 2)
        assertTrue(moments.getValue(2) > letter && moments.getValue(2 + 1 + 2) > moments.getValue(2))
        assertEquals(0, TypingPace("", SPOKEN).letters(SPOKEN))
    }

    @Test
    fun whatNobodySaidStandsBetweenTheLinesAndCannotBeTakenUp() =
        Page(2).run {
            asides = listOf(RecordAside(1, "She looks away."))
            play {
                advance(SETTLE)
                val note = nodes().single { "She looks away." in it.texts }
                assertFalse(note.selectable)
                val (first, second) = listOf(1, 2).map { line -> nodes().single { it.takes(line) }.boundsInRoot }
                assertTrue(note.boundsInRoot.top >= first.bottom && note.boundsInRoot.bottom <= second.top)
                assertTrue(nodes().any { "She looks away." in it.description && it.isAnnounced })
                asides = asides + RecordAside(2, "Rain.")
                advance(SETTLE)
                assertTrue(nodes().any { it.description == "Rain." && it.isAnnounced })
            }
        }

    @Test
    fun aHindiVowelSignComesTogetherWithItsLetter() {
        val name = TypingPace("मीनू", SPOKEN)
        assertEquals(listOf(0, 1, 2), listOf(0L, SPOKEN / 2, SPOKEN).map(name::letters))
    }

    private fun SemanticsNode.takes(line: Int) = selectable && description.startsWith("Line $line.")

    private val SemanticsNode.isAnnounced: Boolean get() = SemanticsProperties.LiveRegion in config

    private val SemanticsNode.texts: List<String>
        get() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun SpokenScreen.sees(number: Int): Boolean =
        nodes().any { it.selectable && it.description.startsWith("Line $number.") }

    private fun SpokenScreen.scroll(by: Float) {
        val scroll = nodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
        assertTrue(scroll(0f, by))
        advance(SETTLE)
    }

    private companion object {
        const val SPOKEN = 1_600L
        const val FRAME = 32L
        const val FOLLOWING = 640L
        const val SETTLE = 2_000L
        const val MANY = 200
        const val BACK = 900f
        const val LINE = "studio.surfaces.hearing.recordLine ("
        const val PAGE = "studio.surfaces.hearing.recordPage ("
    }
}

private const val WORDS = "It was there, and then it was gone. Nobody saw it leave."
private const val HEIGHT = 480

private val SemanticsNode.selectable: Boolean get() = config.getOrNull(SemanticsProperties.Selected) != null
private val SemanticsNode.chosen: Boolean get() = config.getOrNull(SemanticsProperties.Selected) == true

/** A record that grows while it is on the screen. */
@Suppress("MagicNumber")
private class Page(
    count: Int,
) {
    var rows by mutableStateOf(List(count) { RecordRow(it + 1, if (it % 2 == 0) "Nell" else "Kit", WORDS) })
    var asides by mutableStateOf(emptyList<RecordAside>())
    var held by mutableStateOf<Int?>(null)
    private val pen = RecordPen(count)

    fun say(spokenMs: Long = 0) {
        rows = rows + RecordRow(rows.size + 1, "Nell", WORDS, spokenMs = spokenMs)
    }

    fun typed(): Int = pen.letters(rows.size, TypingPace(WORDS, rows.last().spokenMs))

    fun play(play: SpokenScreen.() -> Unit) =
        spokenScreen({
            StudioTheme(reduceMotion = false) {
                hearingDesk {
                    Box(Modifier.height(HEIGHT.dp)) {
                        val sheet = RecordSheet("Hearing", rows.toPersistentList(), asides = asides.toPersistentList())
                        recordPage(sheet, pen, held, { held = it })
                    }
                }
            }
        }, play)

    /** The composables of the hearing that ran during [work]. */
    @OptIn(InternalComposeTracingApi::class)
    fun traced(work: () -> Unit): List<String> {
        val ran = mutableListOf<String>()
        Composer.setTracer(
            object : CompositionTracer {
                override fun traceEventStart(
                    key: Int,
                    dirty1: Int,
                    dirty2: Int,
                    info: String,
                ) {
                    if (info.startsWith("studio.surfaces.hearing.")) ran += info
                }

                override fun traceEventEnd() = Unit

                override fun isTraceInProgress(): Boolean = true
            },
        )
        try {
            work()
        } finally {
            Composer.setTracer(null)
        }
        return ran
    }
}
