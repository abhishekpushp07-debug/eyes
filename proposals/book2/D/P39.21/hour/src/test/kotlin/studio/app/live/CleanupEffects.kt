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
internal class CleanupEffects(
    private val key: Key, val owner: Owner, id: Long, previous: CleanupEffects? = null,
    // A collision at the cleanup boundary must never reset the real budget or alarm issuer.
    private val cleanupId: Long = id,
) {
    // A replacement reuses the title-indexed OS slots and the same retained budget.
    private class Host {
        val budget = RetainedBudget()
        val bindings = mutableMapOf<Long, Pair<Key, Long>>()
        var registered: ArrivalAlarm? = null
        var device: ArrivalAlarm? = null
        val cancellations = mutableListOf<ArrivalAlarm>()
        var notifications = 0
        var posted = false
        var dropDismissal = false
        val notifier = SystemNotifierImpl({}, { fail("unexpected post") }, {
            if (!dropDismissal) {
                notifications++
                posted = false
            }
        })
        val alarms = ArrivalAlarms(notifier, CadenceMath::effectiveEnd, {
            registered = it
            device = it
        }, {
            val alarm = assertNotNull(device)
            assertEquals(alarm.title, it)
            cancellations += alarm
            device = null
        })
    }

    private val host: Host = previous?.host ?: Host()
    private val budget = host.budget
    private val alarms = host.alarms
    private var registered by host::registered
    private val device by host::device
    var posted by host::posted
    var dropDismissal by host::dropDismissal
    private val previousAlarms = host.cancellations.size
    private val previousNotifications = host.notifications
    private val cancellations get() = host.cancellations.drop(previousAlarms)
    private val notifications get() = host.notifications - previousNotifications
    private var deliveries = 0
    private var liveDelivery = false
    private val candidate = Candidate(
        key.title, Kind.Arrival, QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0)), true,
    )
    private val charge = RetainedBudget.Wake(id, key.title, Kind.Arrival, key.initialEnd)
    private var current = charge
    var withdrawals = 0
    var acknowledge: (() -> Unit) -> Unit = { it() }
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

    private val message = ArrivalNotification(key.title, "sample", "line", PublicArrival(key.title, "label"))
    private val initial = ArrivalAlarm(charge.id, key.title, charge.due)
    private val link = ArrivalLink<Wake>(key.occurrence, initial)
    private val late = Instant.parse("2026-01-02T22:15:00Z").toEpochMilli()
    private var budgetSlot = Slot(Registration(key, cleanupId, charge.due, 0), true)
    private val receiver = ArrivalReceiver(alarms, { late }) { alarm, now, _ ->
        assertEquals(initial, alarm)
        val answer = budget.fire(charge, budget.authorize(charge), now, UTC, candidate)
        val due = assertIs<BudgetVerdict.Shift>(answer).toEpochMs
        current = charge.copy(due = due, revision = 1)
        budgetSlot = Slot(Registration(key, cleanupId, current.due, current.revision), true)
        due
    }
    var shifted: ArrivalAlarm
        private set
    var target: Registration
        private set
    private var grant: RetainedBudget.Grant
    private var issued: Owner.Removal? = null
    private val rearms = mutableListOf<Reading>()

    init {
        assertTrue(alarms.schedule(charge.id, message, key.setAt, charge.due))
        assertNull(host.bindings.put(charge.id, key to cleanupId))
        assertTrue(budget.scheduleArrival(charge, key.setAt) {
            assertTrue(liveDelivery)
            deliveries++
        })
        receiver.receive(initial)
        shifted = assertNotNull(registered)
        assertEquals(initial.copy(due = Instant.parse("2026-01-03T07:00:00Z").toEpochMilli(), revision = 1), shifted)
        target = Registration(key, cleanupId, shifted.due, shifted.revision)
        assertEquals(target, budgetSlot.registration)
        grant = assertNotNull(budget.authorize(current))
    }

    private fun slot(alarm: ArrivalAlarm?): Slot {
        if (alarm == null) return Slot(target, false)
        val (bound, id) = host.bindings.getValue(alarm.id)
        return Slot(Registration(bound.copy(title = alarm.title), id, alarm.due, alarm.revision), true)
    }

    fun retained(authorized: Key?) =
        Reading(authorized, budgetSlot, slot(registered), slot(device), Slot(budgetSlot.registration, posted))

    fun read(authorized: Key?) = observe(retained(authorized))

    private fun issue(command: Owner.Removal, mutate: () -> Unit): Dispatch {
        issued = command
        val status = dispatch(mutate)
        if (status == Dispatch.Rejected && issued === command) issued = null
        return status
    }

    fun withdraw(command: Owner.Removal): Dispatch {
        val expected = command.target
        assertEquals(Slot(expected, true), budgetSlot)
        val mirror = ArrivalAlarm(current.id, current.title, current.due, current.revision)
        var status = Dispatch.Rejected
        link.cancel(expected.key.occurrence, registered, mirror) {
            assertEquals(shifted, it)
            status = issue(command) {
                command.mutate {
                    withdrawals++
                    budget.withdraw(it.id)
                    budgetSlot = Slot(expected, false)
                    afterWithdrawal()
                }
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

    fun cancel(command: Owner.Removal, alarmPresent: Boolean, cleared: () -> Unit): Dispatch {
        val expected = command.target
        cancellationAttempts++
        assertEquals(Slot(expected, false), budgetSlot)
        assertEquals(Slot(expected, alarmPresent), slot(registered))
        assertEquals(registered, device)
        return issue(command) {
            command.mutate {
                if (alarmPresent) {
                    alarms.opened(expected.key.title)
                    if (!delayRegistrationClear) registered = null
                } else {
                    assertTrue(posted)
                    host.notifier.opened(expected.key.title)
                }
                afterCancellation()
            }
            acknowledge { command.cleared(cleared) }
        }
    }

    fun earlyRearm(now: Long): Owner.Rearm? {
        val previous = target
        val old = shifted
        val prior = current
        val held = grant
        assertTrue(now < old.due)
        alarms.deliver(old, now) { _, _, _ -> fail("early alarm reached budget") }
        shifted = assertNotNull(registered)
        assertEquals(old.copy(revision = old.revision + 1), shifted)
        assertEquals(shifted, device)
        val renewed = budget.rearmArrival(prior, now, clockChanged = false)
        if (budgetSlot.present) {
            current = assertNotNull(renewed)
            assertEquals(prior.copy(revision = shifted.revision), current)
            grant = assertNotNull(budget.authorize(current))
        } else {
            assertNull(renewed)
            current = prior.copy(revision = shifted.revision)
            assertNull(budget.authorize(current))
        }
        assertNull(budget.fire(prior, held, old.due, UTC, candidate))
        target = Registration(key, cleanupId, shifted.due, shifted.revision)
        budgetSlot = Slot(target, budgetSlot.present)
        if (issued == null) return Owner.Rearm(previous, target)
        rearms += retained(key)
        return null
    }

    // The dispatcher keeps the issued object separately from the platform and both display saves.
    fun retirementSnapshot(): Owner.Retirement {
        val command = assertNotNull(issued)
        assertEquals(command.target.copy(revision = command.target.revision + rearms.size), target)
        assertEquals(rearms.last(), retained(key))
        return Owner.Retirement(command, target, rearms.dropLast(1))
    }

    fun retire(): Owner.Retirement {
        val receipt = retirementSnapshot()
        rearms.clear()
        issued = null
        return receipt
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

    fun supersede(newKey: Key, nextCleanupId: Long = current.id + 1): CleanupEffects {
        assertEquals(key.copy(occurrence = newKey.occurrence), newKey)
        assertTrue(newKey.occurrence > key.occurrence)
        if (budgetSlot.present) budget.withdraw(current.id)
        budgetSlot = Slot(target, false)
        assertNull(budget.fire(current, grant, shifted.due, UTC, candidate))
        return CleanupEffects(newKey, owner, current.id + 1, this, nextCleanupId)
    }

    fun verifyLive() {
        val live = Slot(target, true)
        assertEquals(Reading(key, live, live, live, live), retained(key))
        assertEquals(listOf(initial), cancellations)
        assertEquals(0, notifications + withdrawals + cancellationAttempts + deliveries)
    }

    fun verifyLiveGrant() {
        liveDelivery = true
        assertEquals(BudgetVerdict.Post, budget.fire(current, grant, shifted.due, UTC, candidate))
        assertNull(budget.fire(current, grant, shifted.due, UTC, candidate))
        assertEquals(1, deliveries)
    }

    fun replace(newKey: Key) {
        val next = charge.copy(id = charge.id + 1)
        assertTrue(alarms.schedule(next.id, message, newKey.setAt, newKey.initialEnd))
        assertNull(host.bindings.put(next.id, newKey to next.id))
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
