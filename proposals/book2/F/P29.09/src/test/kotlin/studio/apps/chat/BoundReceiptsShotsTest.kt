package studio.apps.chat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.BoundReceipts
import studio.kernel.StoryInstant

/** Draw-command and copy assertions for the SHOT fixtures. No Android pixels are compared here. */
internal class BoundReceiptsShotsTest {
    private fun fixture(target: Receipt): BoundReceipts {
        val sent = StoryInstant(80)
        val row = assertNotNull(BoundReceipts.open(BoundReceipts.Binding("sample", sent, target, 0), 0))
        row.advance(0, sent, false, true, false) { true }
        return row
    }

    private fun BoundReceipts.marks(ticks: Boolean = true) = buildList {
        draw(ticks, { offset, accent -> add("check $offset $accent") }, { x, y -> add("dot $x $y") })
    }

    @Test fun threeDistinctShapesOnlyOnChat() {
        assertEquals(listOf("check 0 false"), fixture(Receipt.SENT).marks())
        assertEquals(listOf("check 0 false", "check 4 false"), fixture(Receipt.DELIVERED).marks())
        assertEquals(listOf("check 0 true", "check 4 true", "dot 3 2"), fixture(Receipt.READ).marks())
        for (state in Receipt.entries) assertEquals(emptyList(), fixture(state).marks(false))
    }

    @Test fun undeliveredInfoPanel() {
        assertEquals(listOf("Sent 1 Jan 1970 · 01:20", "Never delivered", "Not read"), fixture(Receipt.SENT).info())
    }
}
