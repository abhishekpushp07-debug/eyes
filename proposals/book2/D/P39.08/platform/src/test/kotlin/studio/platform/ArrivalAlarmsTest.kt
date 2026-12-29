package studio.platform

import java.io.IOException
import org.junit.Assert.*
import org.junit.Test
import studio.platform.notify.*

class ArrivalAlarmsTest {
    private val a = ArrivalNotification("a", "s", "x", PublicArrival("t", "p"))
    private var now = 100L
    private val pending = mutableMapOf<String, ArrivalAlarm>()
    private val posted = mutableListOf<ArrivalNotification>()
    private var calls = 0
    private var caps = 0
    private val notifier = SystemNotifierImpl({}, { posted.add(it) }, {})
    private val alarms = ArrivalAlarms(notifier, { start, end, at ->
        caps++
        minOf(end, at + (end - start))
    }, { pending[it.title] = it }, { pending.remove(it) })
    private var decide: (() -> Unit) -> Long? = { send -> send(); null }
    private val receiver = ArrivalReceiver(alarms, { now }) { alarm, at, send ->
        assertEquals(now, at)
        assertTrue(at >= alarm.due)
        calls++
        decide(send)
    }

    private fun arm(id: Long = 1, notice: ArrivalNotification = a): ArrivalAlarm {
        assertTrue(alarms.schedule(id, notice, 50, 100))
        return pending.getValue(notice.titleId)
    }

    @Test fun onePerTitleAndOpenNowInvalidatesBothSavedCopies() {
        val old = arm()
        val other = arm(2, a.copy(titleId = "b"))
        val fresh = arm(3)
        assertEquals(2, pending.size)
        assertFalse(alarms.schedule(1, a, 50, 100))
        receiver.receive(old)
        assertEquals(fresh, pending["a"])
        alarms.opened("a")
        repeat(2) {
            receiver.receive(fresh.copy())
            assertFalse(alarms.schedule(3, a, 50, 100))
        }
        assertEquals(listOf(other), pending.values.toList())
        assertEquals(0, calls)
        receiver.receive(other)
        assertEquals("b", posted.single().titleId)
    }

    @Test fun allFourChangesUseOriginalIntervalAndNeverUndoAnEarlierCap() {
        val old = arm()
        now = 60
        receiver.changed(ClockChange.Boot)
        receiver.changed(ClockChange.PackageReplaced)
        assertEquals(100L, pending.getValue("a").due)
        now = 10
        receiver.changed(ClockChange.Time)
        assertEquals(60L, pending.getValue("a").due)
        now = 55
        receiver.changed(ClockChange.Zone)
        assertEquals(60L, pending.getValue("a").due)
        assertEquals(4, caps)
        now = 120
        receiver.receive(old)
        assertEquals(0, calls)
        receiver.receive(pending.getValue("a"))
        assertEquals(listOf(a), posted)
    }

    @Test fun earlyAlarmRearmsAndLateDuplicateBroadcastsSendOnce() {
        val early = arm()
        now--
        receiver.receive(early)
        val current = pending.getValue("a")
        assertEquals(100L, current.due)
        assertEquals(0, calls)
        now = 125
        receiver.receive(early.copy())
        assertEquals(0, calls)
        repeat(3) { receiver.receive(current.copy()) }
        assertEquals(1, calls)
        assertTrue(pending.isEmpty())
        assertEquals(listOf(a), posted)
    }

    @Test fun shiftedGrantCannotSendEvenDuringNextBudgetDecision() {
        lateinit var stale: () -> Unit
        decide = { send -> stale = send; 150L }
        val first = arm()
        receiver.receive(first)
        val shifted = pending.getValue("a")
        assertEquals(150L, shifted.due)
        stale()
        now = 150
        receiver.receive(first)
        decide = { stale(); null }
        receiver.receive(shifted)
        stale()
        assertEquals(2, calls)
        assertTrue(posted.isEmpty())
        assertTrue(pending.isEmpty())
    }

    @Test fun openingOrReplacingWhileCheckingBudgetWithdrawsRelease() {
        val old = arm()
        decide = { send ->
            arm(2)
            send()
            150L
        }
        receiver.receive(old)
        assertEquals(2L, pending.getValue("a").id)
        decide = { send ->
            alarms.opened("a")
            send()
            150L
        }
        receiver.receive(pending.getValue("a"))
        assertTrue(posted.isEmpty())
        assertTrue(pending.isEmpty())
    }

    @Test fun nestedUseAndAmbiguousDeliveryAreSpent() {
        val alarm = arm()
        decide = { send ->
            receiver.receive(alarm)
            repeat(2) { send() }
            throw IOException()
        }
        assertThrows(IOException::class.java) { receiver.receive(alarm) }
        repeat(2) { receiver.receive(alarm.copy()) }
        assertEquals(1, calls)
        assertEquals(listOf(a), posted)
        assertTrue(pending.isEmpty())
    }
}
