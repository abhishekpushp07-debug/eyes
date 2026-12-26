package studio.ui.phone

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.Graphemes
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.Previews
import studio.ui.phone.notify.lockCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class NoticePreviewTest {
    private val style = noticeStyle(false)

    @Test
    fun lockPreviewFitsTwoLinesAtEachTextScale() {
        val body = "Status update\n" + "👨‍👩‍👧‍👦 Check the gate and leave a note. ".repeat(MESSAGE_REPEATS)
        val original = Arrival(SEQUENCE, "thread", "Name", body)
        val short = original.copy(preview = "Brief")
        val counted = NoticeGroup(original, GROUP_COUNT)
        val group = mutableStateOf(counted)
        val scale = mutableStateOf(NORMAL_SCALE)

        withPreview(group, { scale.value }) { view ->
            for (fontScale in listOf(NORMAL_SCALE, LARGE_SCALE, DOUBLE_SCALE)) {
                scale.value = fontScale
                group.value = counted
                view.settleShell()
                view.resizeShell(PHONE_WIDTH, PHONE_HEIGHT)
                val wide = view.fittedPreview(body)
                view.resizeShell(NARROW_WIDTH, PHONE_HEIGHT)
                val narrow = view.fittedPreview(body)
                assertTrue(narrow.layoutInput.text.length < wide.layoutInput.text.length)

                group.value = counted.copy(newest = short)
                view.settleShell()
                val brief = view.previewLayout(short.preview)
                assertEquals(short.preview, brief.layoutInput.text.text)
                assertFalse(brief.hasVisualOverflow)
            }
        }
    }

    @Test
    fun longSenderFitsOneLineAndKeepsTheNameAndTarget() {
        val sender = "A\u0301B\u0327".repeat(UNBROKEN_REPEATS)
        val row = Arrival(SEQUENCE, "thread", sender, "Brief")
        val group = mutableStateOf(NoticeGroup(row, GROUP_COUNT))
        var opened: Arrival<String>? = null

        withPreview(group, { DOUBLE_SCALE }, { opened = it }) { view ->
            view.resizeShell(NARROW_WIDTH, PHONE_HEIGHT)
            view.fittedPreview(sender, TITLE_LINES)
            assertEquals(
                row.preview,
                view
                    .previewLayout(row.preview)
                    .layoutInput.text.text,
            )
            val card = view.shellNodes().single { it.noticeDescription() == style.description(row) }
            assertTrue(card.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertEquals(row, opened)
        }
    }

    @Test
    fun narrowUnbrokenPreviewKeepsTheFullDescriptionAndOpenTarget() {
        val body = "A\u0301B\u0327".repeat(UNBROKEN_REPEATS)
        val original = Arrival(SEQUENCE, "thread", "Name", body)
        val counted = NoticeGroup(original, GROUP_COUNT)
        val group = mutableStateOf(counted)
        var opened: Arrival<String>? = null

        withPreview(group, { DOUBLE_SCALE }, { opened = it }) { view ->
            view.resizeShell(NARROW_WIDTH, PHONE_HEIGHT)
            val withCount = view.fittedPreview(body)
            val button = view.shellNodes().single { it.noticeDescription() == style.description(original) }
            assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertEquals(original, opened)

            group.value = counted.copy(count = SINGLE_NOTICE)
            view.settleShell()
            val withoutCount = view.fittedPreview(body)
            assertTrue(withCount.layoutInput.constraints.maxWidth < withoutCount.layoutInput.constraints.maxWidth)
        }
    }

    private fun withPreview(
        group: State<NoticeGroup<String>>,
        fontScale: () -> Float,
        onOpen: (Arrival<String>) -> Unit = {},
        check: (ComposeView) -> Unit,
    ) = withShell({
        CompositionLocalProvider(LocalDensity provides Density(MDPI, fontScale())) {
            lockCard(group.value, style, Modifier, onOpen)
        }
    }, check)

    private fun ComposeView.fittedPreview(
        original: String,
        lines: Int = Previews.MAX_LINES,
    ): TextLayoutResult {
        val layout = previewLayout(original)
        val excerpt = layout.layoutInput.text.text
        assertTrue(excerpt.endsWith("…"))
        val prefix = excerpt.removeSuffix("…")
        assertTrue(prefix.isNotEmpty())
        assertEquals(prefix, Graphemes.take(original, Graphemes.count(prefix)))
        assertEquals(lines, layout.lineCount)
        assertFalse(layout.hasVisualOverflow)
        repeat(layout.lineCount) { assertFalse(layout.isLineEllipsized(it)) }
        return layout
    }

    private fun ComposeView.previewLayout(original: String): TextLayoutResult {
        val detail =
            shellNodes(unmerged = true).single { node ->
                val text =
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text
                // The sample avatar also contains the sender’s first character.
                text != null && text != original.first().toString() && original.startsWith(text.removeSuffix("…"))
            }
        val layouts = mutableListOf<TextLayoutResult>()
        assertTrue(detail.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        return layouts.single()
    }

    private companion object {
        const val SEQUENCE = 5L
        const val GROUP_COUNT = 12
        const val SINGLE_NOTICE = 1
        const val TITLE_LINES = 1
        const val MESSAGE_REPEATS = 12
        const val UNBROKEN_REPEATS = 40
        const val PHONE_WIDTH = 412
        const val NARROW_WIDTH = 224
        const val PHONE_HEIGHT = 915
        const val MDPI = 1f
        const val NORMAL_SCALE = 1f
        const val LARGE_SCALE = 1.3f
        const val DOUBLE_SCALE = 2f
    }
}
