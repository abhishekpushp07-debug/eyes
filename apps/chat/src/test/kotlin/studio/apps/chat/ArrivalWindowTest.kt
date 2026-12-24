package studio.apps.chat

import studio.apps.chat.timeline.Arrival
import studio.apps.chat.timeline.ArrivalWindow
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Synthetic message numbers and millisecond offsets within the 90 ms burst.
@Suppress("MagicNumber")
internal class ArrivalWindowTest {
    private val player = ContactId("me")
    private val sender = ContactId("sender")
    private val window = ArrivalWindow()

    private fun message(
        seq: Int,
        from: ContactId = sender,
    ) = Item.Bubble(seq, null, from, Body.Text("Message"))

    @Test
    fun onlyNewIncomingRowsOfAnAppliedVisibleBatchAnimate() {
        val history = listOf(message(1))
        val initial = window.prepare(history, player, true, 0)
        assertNull(initial[1])
        initial.commit()
        val first = history + message(2)
        val dropped = window.prepare(first, player, true, 5)
        assertEquals(Arrival.Enter(5), dropped[2])
        val rows = first + message(3, player) + message(4)
        val visible = window.prepare(rows, player, true, 15)
        assertNull(visible[1])
        assertEquals(Arrival.Enter(15), visible[2])
        assertNull(visible[3])
        assertEquals(Arrival.Enter(75), visible[4])
        visible.commit()
        val background = window.prepare(rows + message(5), player, false, 30)
        assertNull(background[5])
        background.commit()
        val resumed = window.prepare(rows + message(5) + message(6), player, true, 60)
        assertNull(resumed[5])
        assertEquals(Arrival.Enter(60), resumed[6])
    }

    @Test
    fun firstArrivalInAnOpenEmptyThreadAndBurstsAcrossFramesShareTheFiveRowCap() {
        window.prepare(emptyList(), player, true, 0).commit()
        val rows = (1..8).map { message(it) }
        val first = window.prepare(rows.take(3), player, true, 10)
        first.commit()
        assertEquals(Arrival.Enter(10), first[1])
        val next = window.prepare(rows, player, true, 30)
        assertEquals(Arrival.Enter(190), next[4])
        assertEquals(Arrival.Enter(250), next[5])
        for (key in 6L..8L) assertNull(next[key])
        next.commit()
        assertNull(window.prepare(rows.take(1), player, true, 1000)[1])
    }
}
