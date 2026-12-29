package studio.app.live

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset.UTC
import kotlin.test.*
import studio.app.live.ArrivalCoordinator.Key
import studio.app.live.ArrivalCoordinator.Wake
import studio.app.live.OwnPaceCleanup.*
import studio.platform.notify.*
import studio.services.core.access.CadenceMath
import studio.services.core.notify.*

/** Separate fake owners for the budget, registration and actual device effect. */
internal class CleanupEffects(private val key: Key, val owner: Owner, id: Long) {
    private val budget = RetainedBudget()
    private val candidate = Candidate(
        key.title, Kind.Arrival, QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0)), true,
    )
    private val charge = RetainedBudget.Wake(id, key.title, Kind.Arrival, key.initialEnd)
    private var current = charge
    private var registered: ArrivalAlarm? = null
    private var device: ArrivalAlarm? = null
    private val cancellations = mutableListOf<ArrivalAlarm>()
    var withdrawals = 0
    private var notifications = 0
    var posted = false
    var dropDismissal = false
    var delayRegistrationClear = false
    var cancellationAttempts = 0
        private set
    var pause = true
    var dispatch: (() -> Unit) -> Dispatch = { apply ->
        apply()
        Dispatch.Completed
    }
    var afterWithdrawal: () -> Unit = {}
    var afterCancellation: () -> Unit = {}
    var observe: (Reading) -> Reading? = { it }

    private val notifier = SystemNotifierImpl({}, { fail("unexpected post") }, {
        if (!dropDismissal) {
            notifications++
            posted = false
        }
    })
    private val alarms = ArrivalAlarms(notifier, CadenceMath::effectiveEnd, {
        registered = it
        device = it
    }, {
        val alarm = assertNotNull(device)
        assertEquals(alarm.title, it)
        cancellations += alarm
        device = null
    })
    private val message = ArrivalNotification(key.title, "sample", "line", PublicArrival(key.title, "label"))
    private val initial = ArrivalAlarm(charge.id, key.title, charge.due)
    private val link = ArrivalLink<Wake>(key.occurrence, initial)
    private val late = Instant.parse("2026-01-02T22:15:00Z").toEpochMilli()
    private var budgetSlot = Slot(Registration(key, charge.id, charge.due, 0), true)
    private val receiver = ArrivalReceiver(alarms, { late }) { alarm, now, _ ->
        assertEquals(initial, alarm)
        val answer = budget.fire(charge, budget.authorize(charge), now, UTC, candidate)
        val due = assertIs<BudgetVerdict.Shift>(answer).toEpochMs
        current = charge.copy(due = due, revision = 1)
        budgetSlot = Slot(Registration(key, current.id, current.due, current.revision), true)
        due
    }
    val shifted: ArrivalAlarm
    val target: Registration
    private val grant: RetainedBudget.Grant

    init {
        assertTrue(alarms.schedule(charge.id, message, key.setAt, charge.due))
        assertTrue(budget.scheduleArrival(charge, key.setAt) { fail("withdrawn release") })
        receiver.receive(initial)
        shifted = assertNotNull(registered)
        assertEquals(initial.copy(due = Instant.parse("2026-01-03T07:00:00Z").toEpochMilli(), revision = 1), shifted)
        target = Registration(key, shifted.id, shifted.due, shifted.revision)
        assertEquals(target, budgetSlot.registration)
        grant = assertNotNull(budget.authorize(current))
    }

    private fun slot(alarm: ArrivalAlarm?): Slot {
        if (alarm == null) return Slot(target, false)
        return Slot(Registration(budgetSlot.registration.key.copy(title = alarm.title), alarm.id, alarm.due, alarm.revision), true)
    }

    fun retained(authorized: Key?) =
        Reading(authorized, budgetSlot, slot(registered), slot(device), Slot(budgetSlot.registration, posted))

    fun read(authorized: Key?) = observe(retained(authorized))

    fun withdraw(expected: Registration): Dispatch {
        assertEquals(Slot(expected, true), budgetSlot)
        val mirror = ArrivalAlarm(current.id, current.title, current.due, current.revision)
        var status = Dispatch.Rejected
        link.cancel(expected.key.occurrence, registered, mirror) {
            assertEquals(shifted, it)
            status = dispatch {
                withdrawals++
                budget.withdraw(it.id)
                budgetSlot = Slot(expected, false)
                afterWithdrawal()
            }
            if (pause && status == Dispatch.Completed) status = Dispatch.Unconfirmed
            status == Dispatch.Completed
        }
        return status
    }

    fun lateAlarm(): Boolean {
        val live = Slot(target, true)
        return owner.applyIfCurrent(Reading(key, live, live, live, Slot(target, false))) {
            receiver.receive(shifted)
            true
        }
    }

    fun confirmRegistrationClear() {
        assertNull(device)
        assertEquals(shifted, registered)
        registered = null
    }

    fun cancel(expected: Registration, alarmPresent: Boolean, cleared: () -> Unit): Dispatch {
        cancellationAttempts++
        assertEquals(Slot(expected, false), budgetSlot)
        assertEquals(Slot(expected, alarmPresent), slot(registered))
        assertEquals(registered, device)
        return dispatch {
            if (alarmPresent) {
                alarms.opened(expected.key.title)
                if (!delayRegistrationClear) registered = null
            } else {
                assertTrue(posted)
                notifier.opened(expected.key.title)
            }
            afterCancellation()
            cleared()
        }
    }

    fun verify(pending: Boolean) {
        assertEquals(1, withdrawals)
        assertNull(budget.fire(current, grant, shifted.due, UTC, candidate))
        val wake = Wake(key.title, key.initialEnd)
        val prior = ArrivalLink.Pending(key.occurrence, key.title, key.initialEnd, wake, false)
        assertNull(link.resolve(shifted, key.occurrence, prior, shifted, shifted))
        assertEquals(if (pending) listOf(initial) else listOf(initial, shifted), cancellations)
        assertEquals(if (pending) 0 else 1, notifications)
        assertEquals(if (pending) shifted else null, device)
    }

    fun replace(newKey: Key) {
        val next = charge.copy(id = charge.id + 1)
        assertTrue(alarms.schedule(next.id, message, newKey.setAt, newKey.initialEnd))
        assertTrue(budget.scheduleArrival(next, newKey.setAt) { fail("replacement delivery") })
        budgetSlot = Slot(Registration(newKey, next.id, next.due, 0), true)
    }

    fun verifyReplacement() {
        val next = charge.copy(id = charge.id + 1)
        assertEquals(initial.copy(id = next.id), device)
        assertEquals(device, registered)
        assertNotNull(budget.authorize(next))
        assertEquals(listOf(initial), cancellations)
        assertEquals(0, notifications)
        assertEquals(1, withdrawals)
    }
}
