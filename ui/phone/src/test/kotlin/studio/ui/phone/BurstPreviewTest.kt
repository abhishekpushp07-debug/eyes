package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.Graphemes
import studio.ui.phone.notify.BannerBurst
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.Previews
import studio.ui.phone.notify.burstSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class BurstPreviewTest {
    @Test
    fun fittedBurstKeepsFullAnnouncementsAndOnlyLabelledRowsDismiss() {
        val label = "Team " + "A\u0301B\u0327".repeat(REPEATS)
        val body = "Update " + "The first message is ready. ".repeat(REPEATS)
        val passive = "More " + "This is another update. ".repeat(REPEATS)
        val rows = BannerBurst(listOf(passive, body, "Brief"), mapOf(LABELLED to label)).visible(THREE_ROWS_MS)
        val palette = noticeStyle(false).palette
        var dismissals = NO_DISMISSALS
        withShell({
            CompositionLocalProvider(LocalDensity provides Density(MDPI, DOUBLE_SCALE)) {
                burstSurface(rows, palette, BannerMotion(NO_MOTION, reduceMotion = true)) {
                    dismissals++
                    true
                }
            }
        }) { view ->
            view.settleShell()
            view.checkExcerpt(label, TITLE_LINES)
            view.checkExcerpt(body, Previews.MAX_LINES)
            view.checkExcerpt(passive, Previews.MAX_LINES)
            val button = view.shellNodes().single { it.config.contains(SemanticsActions.OnClick) }
            assertEquals(listOf(AnnotatedString(label), AnnotatedString(body)), button.config[SemanticsProperties.Text])
            assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertEquals(ONE_DISMISSAL, dismissals)
        }
    }

    private fun ComposeView.checkExcerpt(
        original: String,
        lines: Int,
    ) {
        val node =
            shellNodes(unmerged = true).single {
                it.config.getOrNull(SemanticsProperties.Text) == listOf(AnnotatedString(original))
            }
        val layouts = mutableListOf<TextLayoutResult>()
        assertTrue(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        val layout = layouts.single()
        val visible = layout.layoutInput.text.text
        assertEquals(lines, layout.lineCount)
        assertFalse(layout.hasVisualOverflow)
        repeat(lines) { assertFalse(layout.isLineEllipsized(it)) }
        assertTrue(visible.endsWith("…"))
        val prefix = visible.removeSuffix("…")
        assertTrue(prefix.isNotEmpty())
        assertEquals(prefix, Graphemes.take(original, Graphemes.count(prefix)))
    }

    private companion object {
        const val REPEATS = 36
        const val LABELLED = 1
        const val THREE_ROWS_MS = 700L
        const val NO_MOTION = 0
        const val MDPI = 1f
        const val DOUBLE_SCALE = 2f
        const val TITLE_LINES = 1
        const val NO_DISMISSALS = 0
        const val ONE_DISMISSAL = 1
    }
}
