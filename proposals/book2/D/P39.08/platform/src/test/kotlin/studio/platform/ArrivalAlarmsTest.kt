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

    @Test fun oneWakeUsesRetainedOrderAndDoesNotTrustStaleOrEarlyTriggers() {
        val first = arm()
        val other = arm(2, a.copy(titleId = "b"))
        assertTrue(alarms.schedule(3, a.copy(titleId = "c"), 50, 200))
        receiver.receiveDue(first.copy(revision = 1)) { _, _ -> error("stale") }
        receiver.receiveDue(pending.getValue("c")) { _, _ -> error("early") }
        lateinit var old: () -> Unit
        receiver.receiveDue(other) { releases, at ->
            assertEquals(now, at)
            assertEquals(listOf(first, other), releases.keys.toList())
            old = releases.getValue(other)
            repeat(2) { releases.getValue(first)() }
            mapOf(first to 160L, other to 150L)
        }
        old()
        assertEquals(setOf("b", "c"), pending.keys)
        val shifted = pending.getValue("b")
        assertEquals(150L, shifted.due)
        now = 150
        receiver.receiveDue(shifted) { batch, _ ->
            old()
            assertEquals(listOf(a), posted)
            batch.getValue(shifted)()
            emptyMap()
        }
        assertEquals(listOf("a", "b"), posted.map { it.titleId })
        assertEquals(setOf("c"), pending.keys)
    }

    @Test fun changedSelectionDuringBatchCannotPostOrShiftTheOldWait() {
        val first = arm()
        val other = arm(2, a.copy(titleId = "b"))
        receiver.receiveDue(first) { batch, _ ->
            receiver.receiveDue(other) { _, _ -> error("nested decision") }
            alarms.opened("a")
            arm(3, a.copy(titleId = "b"))
            batch.values.forEach { it() }
            batch.keys.associateWith { 200L }
        }
        assertTrue(posted.isEmpty())
        assertEquals(ArrivalAlarm(3, "b", 100), pending.values.single())
    }

    @Test fun uncertainBatchIsSpentEvenIfTheBudgetKeptTheCallbacks() {
        val first = arm()
        val other = arm(2, a.copy(titleId = "b"))
        lateinit var retained: Collection<() -> Unit>
        assertThrows(IOException::class.java) {
            receiver.receiveDue(first) { batch, _ ->
                retained = batch.values
                batch.getValue(other)()
                throw IOException()
            }
        }
        retained.forEach { it() }
        repeat(2) {
            receiver.receive(first.copy())
            receiver.receive(other.copy())
        }
        assertEquals(0, calls)
        assertTrue(pending.isEmpty())
        assertEquals(listOf("b"), posted.map { it.titleId })
    }
}
