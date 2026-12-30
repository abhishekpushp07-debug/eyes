package studio.apps.calls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.query.CallLog
import studio.engine.session.HistoryItem
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalTextLayoutAudit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Rows, seconds and words of small calls.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class KeptCallTest {
    private val me = ContactId("me")
    private val orla = ContactId("orla")
    private val call =
        CallLog.Entry(1, 10..14, "Orla", orla, null, CallLog.Way.Answered, seconds = 60, kept = ThreadId("call-orla"))
    private val rows =
        listOf(
            row(8, orla, "Before the call."),
            row(10, orla, "One two three four five."),
            row(11, me, "One two three four five."),
            row(12, orla, "One two three four five six seven eight nine ten."),
            row(15, orla, "After it."),
        )

    private fun row(
        seq: Int,
        from: ContactId,
        text: String,
        episode: Int = 1,
    ) = HistoryItem(seq, episode, Item.Bubble(seq, null, from, Body.Text(text)), history = false)

    @Test
    fun everyWordHasTheSecondAtWhichItWasSaid() {
        val lines = call.words(rows, me)
        assertEquals(listOf(10, 11, 12), lines.map { it.seq })
        assertEquals(listOf(0, 15, 30), lines.map { it.atSec })
        assertEquals(listOf(false, true, false), lines.map { it.mine })
        assertEquals(listOf(0, 2, 4), call.copy(seconds = null).words(rows, me).map { it.atSec })
    }

    @Test
    fun aCallThatNobodyKeptAndAnotherNightOfferNothing() {
        assertEquals(emptyList(), call.copy(kept = null).words(rows, me))
        assertEquals(emptyList(), call.copy(episode = 2).words(rows, me))
        assertEquals(emptyList(), call.words(listOf(row(11, orla, "Then.", episode = 2)), me))
    }

    @Test
    fun aLongCallCountsInMinutes() = assertEquals(listOf("0:09", "1:06", "62:40"), listOf(9, 66, 3_760).map(::clock))

    @Test
    fun itOpensAtTheLineOfItsPin() {
        val lines = List(60) { KeptLine(it, "Line $it", mine = it % 2 == 1, atSec = it) }
        val page =
            KeptPage(
                "Orla",
                listOf("Recording · 0:52", "3 Nov 2030"),
                lines,
                lines.associate { it.seq to Mark.None },
            )
        val hung = mutableListOf<Int>()
        onPhone({ shown(page, at = 40, hung::add) }) {
            assertTrue(nodes().any { it.words == "Orla, 0:40. Line 40" })
            assertTrue(nodes().any { it.words == "You, 0:39. Line 39" }, "The line before it is still in sight")
            assertTrue(nodes().none { it.words.endsWith("Line 0") })
            assertTrue(nodes().first { it.words == "Save as evidence" }.press?.invoke() == true)
            assertEquals(listOf(39), hung)
        }
    }

    /** An eye runs down the times, so each of them stays on one line. */
    @Test
    fun aLongCallKeepsItsTimesWholeInLargeLetters() {
        val lines = listOf(9, 760, 3_760).map { KeptLine(it, "At $it", mine = false, atSec = it) }
        val page = KeptPage("Orla", listOf("Recording"), lines, lines.associate { it.seq to Mark.None })
        val before = RuntimeEnvironment.getFontScale()
        try {
            for (scale in listOf(1f, 2f)) {
                RuntimeEnvironment.setFontScale(scale)
                val laid = mutableMapOf<String, TextLayoutResult>()
                val audit = { text: TextLayoutResult -> laid[text.layoutInput.text.text] = text }
                onPhone({
                    CompositionLocalProvider(LocalTextLayoutAudit provides audit) { shown(page, at = null) {} }
                }) {
                    for (time in listOf("0:09", "12:40", "62:40")) {
                        val text = laid.getValue(time)
                        val whole = text.lineCount == 1 && !text.hasVisualOverflow
                        assertTrue(whole, "$time at $scale: ${text.lineCount} lines")
                    }
                }
            }
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    @Test
    fun aLineShowsHowItHangs() {
        val lines = List(4) { KeptLine(it, "Line $it", mine = false, atSec = it) }
        val marks = lines.map { it.seq }.zip(Mark.entries).toMap()
        onPhone({
            shown(KeptPage("Orla", listOf("Recording · 0:52", "3 Nov 2030"), lines, marks, full = true), at = null) {}
        }) {
            assertEquals(listOf(false, true, true), nodes().mapNotNull(::hangs))
            assertTrue(nodes().any { it.config.getOrNull(SemanticsProperties.LiveRegion) != null })
        }
    }

    private fun hangs(node: SemanticsNode): Boolean? = node.config.getOrNull(SemanticsProperties.Selected)

    @Composable
    private fun shown(
        page: KeptPage,
        at: Int?,
        hang: (Int) -> Unit,
    ) = CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
        StudioTheme { keptCall(page, at, { hang(it.seq) }) {} }
    }
}
