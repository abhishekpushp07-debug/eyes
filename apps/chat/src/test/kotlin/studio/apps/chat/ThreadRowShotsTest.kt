package studio.apps.chat

import android.icu.text.BreakIterator
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ROW_HEIGHT_DP
import studio.apps.chat.list.Receipt
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.threadRow
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Fixed cases span two font scales and every receipt.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ThreadRowShotsTest {
    @Test
    fun fullLabelsAndHitTargetsSurviveTruncation() {
        val base = sampleRow(0)
        val receipts = Receipt.entries.map { base.copy(receipt = it) }
        val long = base.copy(label = base.label.copy(title = "Long ".repeat(20)), preview = "Body ".repeat(50))
        val cases = listOf(base, base.copy(unread = 3), base, base.copy(preview = "Photo"), long) + receipts
        val clicked = mutableListOf<ThreadId>()
        for (scale in listOf(1f, 1.3f)) {
            withConversation(ChatViewport(height = 915, scale = scale), {
                Column {
                    cases.forEachIndexed { index, row ->
                        threadRow(row, mutableStateOf(index == 2), sampleStyle(), RowActions(clicked::add))
                    }
                }
            }) { view ->
                val nodes = view.chatNodes().filter { it.chatLabel() != null }
                assertEquals(cases.size, nodes.size)
                assertTrue(nodes.all { it.size.height == ROW_HEIGHT_DP })
                assertTrue(nodes[1].chatLabel().orEmpty().endsWith("3 unread"))
                assertTrue(nodes[2].chatLabel().orEmpty().contains("typing…"))
                assertTrue(nodes[4].chatLabel().orEmpty().contains(long.preview))
                assertTrue(
                    nodes
                        .first()
                        .config[SemanticsActions.OnClick]
                        .action
                        ?.invoke() == true,
                )
                assertEquals(base.label.id, clicked.last())
            }
        }
    }

    @Test
    fun narrowPreviewReservesTheReceiptAndKeepsTheWholeSpokenMessage() {
        val short = sampleRow(1).copy(preview = "OK")
        val long = short.copy(preview = "Train 👩🏽‍🚀 ".repeat(16), receipt = Receipt.READ, unread = 12)
        for (scale in listOf(1f, 1.3f, 2f)) {
            val clicked = mutableListOf<ThreadId>()
            withConversation(ChatViewport(width = 320, scale = scale), {
                Column {
                    threadRow(short, mutableStateOf(false), sampleStyle(), RowActions(clicked::add))
                    threadRow(long, mutableStateOf(false), sampleStyle(), RowActions(clicked::add))
                }
            }) { view ->
                val row = view.chatNodes().single { long.preview in it.chatLabel().orEmpty() }
                TimelineFinger(view, row.boundsInRoot.center).lift()
                assertEquals(listOf(long.label.id), clicked)
                val layouts = view.rowLayouts()
                assertTrue(layouts.any { it.layoutInput.text.text == short.preview })
                val body =
                    layouts.single {
                        it.layoutInput.text.text
                            .startsWith("T")
                    }
                assertEquals(1, body.lineCount)
                assertTrue(!body.isLineEllipsized(0) && !body.didOverflowHeight)
                assertTrue(body.getLineRight(0) - body.getLineLeft(0) <= body.size.width + 1f)
                val shown = body.layoutInput.text.text
                assertTrue(shown.endsWith("…") && long.preview.startsWith(shown.dropLast(1)))
                val end = shown.lastIndex
                val chars = BreakIterator.getCharacterInstance()
                chars.setText(long.preview)
                assertTrue(chars.isBoundary(end))
            }
        }
    }

    @Test
    fun joiningLettersStillFitAfterTheCutAndBothLinesKeepTheirHeight() {
        val base = sampleRow(2)
        val title = "المرسل".repeat(33)
        val row = base.copy(label = base.label.copy(title = title), preview = "نعم")
        for (scale in listOf(1f, 2f)) {
            withConversation(ChatViewport(width = 412, scale = scale), {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    threadRow(row, mutableStateOf(false), sampleStyle(), RowActions({}))
                }
            }) { view ->
                assertTrue(view.chatNodes().any { title in it.chatLabel().orEmpty() })
                val layouts = view.rowLayouts()
                assertTrue(
                    layouts.any {
                        it.layoutInput.text.text
                            .endsWith("…")
                    },
                )
                assertTrue(layouts.any { it.layoutInput.text.text == row.preview })
                assertTrue(layouts.none { it.isLineEllipsized(0) || it.didOverflowHeight })
            }
        }
    }

    private fun ComposeView.rowLayouts(): List<TextLayoutResult> {
        val layouts = mutableListOf<TextLayoutResult>()
        for (node in mediaNodes()) {
            val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: continue
            assertTrue(read(layouts))
        }
        return layouts
    }
}
