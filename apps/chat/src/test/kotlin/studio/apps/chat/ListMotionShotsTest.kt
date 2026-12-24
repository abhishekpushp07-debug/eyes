package studio.apps.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.LocalBadgeEffect
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadCell
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
import studio.ui.kit.tokens.MotionTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ListMotionShotsTest {
    @Test
    fun risingAndFirstAppearanceSettleInBothModes() {
        for (reduced in listOf(false, true)) {
            val motion = ListMotion(if (reduced) MotionTokens.Reduced else MotionTokens.Default, Color.White)
            val cells = List(5) { cell(it) }
            val order = mutableStateOf(cells.dropLast(1))
            val style = sampleStyle()
            val actions = RowActions({})
            val scroll = LazyListState()
            withConversation(content = {
                CompositionLocalProvider(LocalBadgeEffect provides { count -> motion.badge(count) }) {
                    threadList(order, scroll, movement = motion.movement) { row, typing, placement ->
                        val new = row.label.id == cells.last().id
                        threadRow(row, typing, style, actions, placement.then(motion.appear(new)))
                    }
                }
            }) { view ->
                order.value = listOf(cells[3]) + cells.take(3)
                repeat(12) {
                    view.settleChat(1)
                    view.assertSeparatePortraits()
                }
                view.settleChat(18)
                assertEquals(
                    cells[3].id.value,
                    scroll.layoutInfo.visibleItemsInfo
                        .first()
                        .key,
                )
                val names = view.chatNodes().mapNotNull { it.chatLabel()?.substringBefore(',') }
                assertEquals(listOf("Contact 3", "Contact 0", "Contact 1", "Contact 2"), names)
                order.value = order.value + cells.last()
                view.settleChat(16)
                assertTrue(view.chatNodes().any { it.chatLabel()?.startsWith("Contact 4") == true })
            }
        }
    }

    private fun ComposeView.assertSeparatePortraits() {
        val frame = captureChat()
        // At x=30 the avatar crosses at most its diameter. Two transparent rows form a longer run.
        var height = 0
        for (y in 0 until frame.height) {
            val color = frame.getPixel(30, y)
            height = if (color != 0 && color != Color.White.toArgb()) height + 1 else 0
            assertTrue(height <= 48, "two portraits overlap during a rise")
        }
        frame.recycle()
    }

    private fun cell(index: Int): ThreadCell {
        val row = sampleRow(index)
        return ThreadCell(row.label.id, mutableStateOf(row), mutableStateOf(false))
    }
}
