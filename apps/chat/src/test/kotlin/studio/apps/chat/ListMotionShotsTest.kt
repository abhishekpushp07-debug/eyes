package studio.apps.chat

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.LocalBadgeEffect
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadCell
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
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
            val motion = ListMotion(reduced, spring(), tween(120))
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
                view.settleChat(30)
                assertEquals(
                    cells[3].id.value,
                    scroll.layoutInfo.visibleItemsInfo
                        .first()
                        .key,
                )
                order.value = order.value + cells.last()
                view.settleChat(16)
                assertTrue(view.chatNodes().any { it.chatLabel()?.startsWith("Contact 4") == true })
            }
        }
    }

    private fun cell(index: Int): ThreadCell {
        val row = sampleRow(index)
        return ThreadCell(row.label.id, mutableStateOf(row), mutableStateOf(false))
    }
}
