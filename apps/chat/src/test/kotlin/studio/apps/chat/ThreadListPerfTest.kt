package studio.apps.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.LocalPreviewLine
import studio.apps.chat.list.ROW_HEIGHT_DP
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadCell
import studio.apps.chat.list.singleLine
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ThreadListPerfTest {
    private val records = List(40) { mutableStateOf(sampleRow(it)) }
    private val signals = List(40) { mutableStateOf(false) }
    private val cells = records.mapIndexed { i, state -> ThreadCell(state.value.label.id, state, signals[i]) }
    private val order = mutableStateOf(cells)
    private val rows = IntArray(40)
    private val previews = IntArray(40)
    private val scroll = LazyListState()
    private val style = sampleStyle()
    private val actions = RowActions({})

    @Test
    fun revealMoveAndTypingAreIsolated() {
        val index = 12
        val target = cells[index]
        withConversation(ChatViewport(height = 40 * ROW_HEIGHT_DP), { sampleList() }) { view ->
            assertTrue(rows.all { it > 0 })
            val before = rows.sum()
            val initial = rows[index]
            records[index].value = records[index].value.copy(preview = "First")
            view.settleChat()
            assertEquals(before + 1, rows.sum())
            assertEquals(initial + 1, rows[index])
            records[index].value = records[index].value.copy(preview = "Newest")
            order.value = listOf(target) + cells.filterNot { it == target }
            view.settleChat()
            assertEquals(before + 2, rows.sum())
            assertEquals(initial + 2, rows[index])
            val start = previews.sum()
            val active = previews[index]
            repeat(100) {
                signals[index].value = !signals[index].value
                view.settleChat()
            }
            assertEquals(start + 100, previews.sum())
            assertEquals(active + 100, previews[index])
            assertEquals(before + 2, rows.sum())
        }
    }

    @Composable
    private fun sampleList() {
        CompositionLocalProvider(
            LocalPreviewLine provides { id, text, font ->
                val index = id.value.substringAfter('-').toInt()
                SideEffect { previews[index]++ }
                singleLine(text, font)
            },
        ) {
            threadList(order, scroll, Modifier) { data, typing, placement ->
                val index =
                    data.label.id.value
                        .substringAfter('-')
                        .toInt()
                SideEffect { rows[index]++ }
                threadRow(data, typing, style, actions, placement)
            }
        }
    }
}
