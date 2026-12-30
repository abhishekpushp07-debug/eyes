package studio.surfaces.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A found line and the button that hands it in, on the smallest phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
@Suppress("MagicNumber") // Sizes of letters.
internal class LineAndButtonTest {
    private val use = Words.of("en").text(LexKeys.EVIDENCE_USE)

    private fun row(
        letters: Float,
        button: Boolean = true,
        check: (line: Rect, press: Rect?) -> Unit,
    ) = spokenScreen({
        val pixels = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(pixels, letters)) {
            Box(Modifier.wrapContentSize(Alignment.TopStart).width(WIDTH.dp)) {
                LineAndButton({ Pressable({}) { Text(LINE, style = Studio.type.body) } }) {
                    if (button) QuietButton(use, {})
                }
            }
        }
    }) {
        val nodes = nodes()
        check(nodes.single { it.label == LINE }.boundsInRoot, nodes.singleOrNull { it.label == use }?.boundsInRoot)
    }

    @Test
    fun theButtonStandsBesideTheLine() =
        row(letters = 1f) { line, press ->
            checkNotNull(press)
            assertTrue(line.right <= press.left && press.center.y in line.top..line.bottom, "$line $press")
            assertEquals(WIDTH, press.right)
        }

    @Test
    fun withTheLargestLettersItStandsUnderTheLineAndTheWordsKeepTheRow() =
        row(letters = 2f) { line, press ->
            checkNotNull(press)
            assertEquals(WIDTH, line.width)
            assertTrue(press.top >= line.bottom && press.height >= TARGET, "$line $press")
            assertEquals(WIDTH, press.right)
        }

    @Test
    fun aLineThatNobodyAsksForHasTheWholeRow() =
        row(letters = 1f, button = false) { line, _ -> assertEquals(WIDTH, line.width) }

    private companion object {
        const val LINE = "The gate stands open. Who was here last?"
        const val WIDTH = 336f
        const val TARGET = 48
    }
}
