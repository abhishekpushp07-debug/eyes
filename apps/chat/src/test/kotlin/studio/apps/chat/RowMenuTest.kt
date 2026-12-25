package studio.apps.chat

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import studio.apps.chat.list.RowMenu
import studio.apps.chat.list.RowMenuPosition
import studio.apps.chat.list.RowOption
import studio.apps.chat.list.SearchEntry
import studio.apps.chat.list.SearchScope
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class RowMenuTest {
    @Test
    fun twoNonDestructiveActionsAndSingleHaptic() {
        val id = ThreadId("sample")
        val routed = mutableListOf<ChatRoute.Info>()
        val searches = mutableListOf<SearchScope>()
        val menu = RowMenu(id, SearchEntry(true, searches::add, "Later"), routed::add)
        var ticks = 0
        assertEquals(listOf(RowOption.INFO, RowOption.SEARCH), menu.show { ticks++ })
        assertEquals(1, ticks)
        RowOption.entries.forEach(menu::select)
        assertEquals(listOf(ChatRoute.Info(id)), routed)
        assertEquals(listOf<SearchScope>(SearchScope.Thread(id)), searches)
        val locked = RowMenu(id, SearchEntry(false, searches::add, "Later"), routed::add)
        assertFalse(locked.enabled(RowOption.SEARCH))
        locked.select(RowOption.SEARCH)
        assertEquals(1, searches.size)
    }

    @Test
    fun menuFollowsTheRowAndTheOverflowButtonWithinTheWindow() {
        val window = IntSize(360, 640)
        val menu = IntSize(160, 120)

        fun open(
            anchor: IntRect,
            direction: LayoutDirection = LayoutDirection.Ltr,
        ) = RowMenuPosition.calculatePosition(anchor, window, direction, menu)

        val upper = IntRect(0, 132, 360, 216)
        assertEquals(IntOffset(200, 216), open(upper))
        assertEquals(IntOffset(200, 420), open(IntRect(0, 540, 360, 624)))
        assertEquals(IntOffset(196, 72), open(IntRect(308, 24, 356, 72)))
        assertEquals(IntOffset(4, 72), open(IntRect(4, 24, 52, 72), LayoutDirection.Rtl))
        assertEquals(IntOffset(0, 216), open(upper, LayoutDirection.Rtl))
        assertEquals(
            IntOffset.Zero,
            RowMenuPosition.calculatePosition(upper, IntSize(130, 100), LayoutDirection.Ltr, menu),
        )
    }
}
