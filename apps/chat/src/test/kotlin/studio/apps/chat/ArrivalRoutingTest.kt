package studio.apps.chat

import studio.apps.chat.live.ArrivalRoute
import studio.apps.chat.live.ArrivalRouting
import studio.apps.chat.live.ConversationFocus
import studio.apps.chat.timeline.AutoScroll
import studio.apps.chat.timeline.NewRows
import studio.apps.chat.timeline.ScrollRequest
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Four focus situations plus an uninterrupted foreign application.
@Suppress("MagicNumber")
class ArrivalRoutingTest {
    @Test
    fun onlyTheOwnerPlaysTheTickAndCoveredThreadsKeepTheirChip() {
        val id = ThreadId("here")
        val scroll = AutoScroll()
        var ticks = 0
        val routing = ArrivalRouting(id, scroll) { ticks++ }
        val open = ConversationFocus(id, false, 0f)
        assertEquals(ArrivalRoute.Inline(ScrollRequest.SpringToBottom), routing.route(1, open))
        assertNull(scroll.chip)
        assertEquals(ArrivalRoute.NewRowsChip, routing.route(2, open.copy(distanceDp = 200f)))
        assertEquals(ArrivalRoute.Notify, routing.route(3, open.copy(visibleThread = ThreadId("other"))))
        assertEquals(ArrivalRoute.Notify, routing.route(4, open.copy(visibleThread = null)))
        assertEquals(NewRows(2, 1), scroll.chip)
        assertEquals(ArrivalRoute.NewRowsChip, routing.route(5, open.copy(coveredByViewerOrInfo = true)))
        assertEquals(NewRows(2, 2), scroll.chip)
        assertEquals(3, ticks)
        assertEquals(ScrollRequest.FirstNew(2), scroll.tapChip())
    }
}
