package studio.apps.files.calls

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.playing
import studio.engine.session.Intent
import studio.kernel.Lexicon
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** The page of a phone that is being played, under a finger and under a screen reader. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class CallFingerTest {
    private var open by mutableStateOf(true)
    private var margin: Dp = Dp.Unspecified
    private var widths: List<Dp> = emptyList()
    private var settle: () -> Unit = {}

    @Test
    fun theNumberFoldsThePaperAndThePinKeepsTheRow() =
        page {
            touch(FIRST, NUMBER_CELL)
            assertEquals(shopRows, rows())
            touch(FIRST, PIN)
            assertEquals(listOf("Kept", null, null, null), states())
            touch(FIRST, PIN)
            assertEquals(listOf(null, null, null, null), states())
        }

    @Test
    fun aScreenReaderHasEveryActOnTheRowItself() =
        page {
            val folds = listOf("Only Out", "Only 4 0 1 1 4", "Only 41 sec", "Only Canal")
            assertEquals(listOf("Keep") + folds, acts(FIRST).map { it.label })
            assertEquals(true, acts(FIRST).single { it.label == folds[NUMBER_CELL] }.action())
            settle()
            assertEquals(shopRows, rows())
            assertEquals("Keep", press(FIRST))
            assertEquals(listOf("Kept", null, null, null), states())
            assertEquals("Let go", press(FIRST))
            assertEquals(listOf(null, null, null, null), states())
        }

    /** He folds the paper, looks something up in another app and comes back. */
    @Test
    fun whoComesBackFindsThePaperAsHeLeftIt() =
        page {
            touch(FIRST, NUMBER_CELL)
            open = false
            settle()
            assertEquals(emptyList(), rows())
            open = true
            settle()
            assertEquals(shopRows, rows())
        }

    private fun page(play: CallScreen.() -> Unit) =
        callTitle.playing(callPack).use { run ->
            run.director.intent(Intent.Focus(inFiles))
            run.advanceUntilIdle()
            val source = CallSource(FILE, callLog, null)
            callScreen({
                StudioTheme(dark = true) {
                    CompositionLocalProvider(LocalStudioLexicon provides Lexicon.layered(Studio.lexicon, words)) {
                        margin = Studio.dimens.minTouchTarget
                        widths = columnWidths(sixtyCalls)
                        if (open) callPage(run.director, callTitle.cast, source, null) {}
                    }
                }
            }) {
                settle = {
                    repeat(ROUNDS) {
                        pass(ROUND)
                        run.advanceUntilIdle()
                    }
                }
                settle()
                play()
            }
        }

    /** The rows on the glass, each a single thing for a screen reader. */
    private fun CallScreen.lines(): List<Pair<Int, SemanticsNode>> =
        nodes().mapNotNull { node ->
            val heard = node.config.getOrNull(SemanticsProperties.ContentDescription)?.first()
            val number = heard?.let(ROW::find) ?: return@mapNotNull null
            number.groupValues.last().toInt() to node
        }

    private fun CallScreen.rows() = lines().map { it.first }

    private fun CallScreen.states() = lines().map { it.second.config.getOrNull(SemanticsProperties.StateDescription) }

    private fun CallScreen.line(row: Int) = lines().single { it.first == row }.second

    private fun CallScreen.acts(row: Int) = line(row).config[SemanticsActions.CustomActions]

    /** The act of a double tap of a screen reader, by its name. */
    private fun CallScreen.press(row: Int): String? {
        val act = line(row).config[SemanticsActions.OnClick]
        assertEquals(true, act.action?.invoke())
        settle()
        return act.label
    }

    /** A finger on what is printed in this [column], or on the margin. */
    private fun CallScreen.touch(
        row: Int,
        column: Int,
    ) {
        val line = line(row).boundsInRoot
        val words = widths.map { it.value }
        val stretch = (line.width - margin.value) / words.sum()
        val inside = words.take(column + PRINTED).sum() + words[column + PRINTED] / HALF
        val x = margin.value + if (column == PIN) -margin.value / HALF else inside * stretch
        tap(line.left + x, line.center.y)
        settle()
    }

    private companion object {
        val ROW = Regex("^Row (\\d+), ")
        val shopRows = sixtyCalls.rows.filter { it.cells[NUMBER_CELL] == SHOP }.map { it.number }
        const val PIN = -1
        const val HALF = 2f
        const val ROUNDS = 4
        const val ROUND = 160L
    }
}
