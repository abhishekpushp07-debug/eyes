package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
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
}
