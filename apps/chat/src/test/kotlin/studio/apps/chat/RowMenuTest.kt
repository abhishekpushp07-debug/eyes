package studio.apps.chat

import studio.apps.chat.list.RowMenu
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
}
