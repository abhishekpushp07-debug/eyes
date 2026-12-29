package studio.app.live

import studio.app.live.ArrivalCoordinator.*
import studio.ui.hub.live.LiveSettings.OwnEdit

/** One serial writer retains this intent outside both saves, bound to the last trusted registration. */
internal class OwnPaceCleanup(
    private val target: Registration,
    private val edit: OwnEdit,
    private val observe: () -> Reading?,
    private val owner: Owner,
    private val withdraw: (Registration) -> Boolean,
    private val cancel: (Registration, alarmPresent: Boolean) -> Unit,
) {
    data class Registration(val key: Key, val id: Long, val due: Long, val revision: Long)

    // Absence is positive evidence for this exact slot. A missing observation is unknown.
    data class Slot(val registration: Registration, val present: Boolean)
    data class Reading(
        val authorized: Key?,
        val budget: Slot?,
        val platform: Slot?,
        val installed: Slot?,
        val posted: Slot?,
    )

    /** Shared by foreground and receiver. Read the retained slots directly, never through the report cache. */
    class Owner(private val retained: () -> Reading?) {
        private var claimed = false

        @Synchronized
        fun applyIfCurrent(expected: Reading, effect: () -> Boolean): Boolean {
            if (claimed) return false
            claimed = true
            return try {
                retained() == expected && effect()
            } finally {
                claimed = false
            }
        }
    }

    private enum class Step { Scheduled, Withdrawing, Cancelling, Clear }
    private var step = Step.Scheduled
    private var withdrawn = false
    private var alarmRemoved = false
    private var dismissed = false
    private var busy = false
    private val wake = Wake(target.key.title, target.due)

    private fun confirmed(): Reading? {
        val actual = observe() ?: return null
        if (actual.authorized != target.key || target.id <= 0 || target.revision < 0) return null
        if (!owner.applyIfCurrent(actual) { true }) return null
        // An exact absence can veto a stale retry even while another owner has yet to confirm removal.
        val absent = Slot(target, false)
        if (step == Step.Withdrawing && actual.budget == absent) withdrawn = true
        if (step == Step.Cancelling && actual.budget == absent) {
            if (actual.platform == absent || actual.installed == absent) alarmRemoved = true
            if (actual.posted == absent) dismissed = true
        }
        val budget = actual.budget ?: return null
        val alarm = actual.platform ?: return null
        val posted = actual.posted ?: return null
        if (budget.registration != target || alarm.registration != target ||
            actual.installed != alarm || posted.registration != target) return null
        if ((withdrawn && budget.present) || (alarmRemoved && alarm.present) ||
            (dismissed && posted.present)) return null
        val valid = when (step) {
            Step.Scheduled -> budget.present && alarm.present
            Step.Withdrawing -> alarm.present
            Step.Cancelling -> !budget.present
            Step.Clear -> !budget.present && !alarm.present && !posted.present
        }
        return actual.takeIf { valid }
    }

    /** Supply this read to OwnPaceConsumer before closing the arrival or touching the gate. */
    fun effects(current: OwnEdit): OwnPaceConsumer.Effects? {
        if (current != edit) return null
        val actual = confirmed() ?: return null
        val alarm = wake.takeIf { actual.installed?.present == true }
        val posted = actual.posted?.present ?: return null
        if (alarm == null && !posted) {
            if (busy) return null
            step = Step.Clear
        }
        return OwnPaceConsumer.Effects(target.key, alarm, posted)
    }

    /** Recheck the exact edit, closed arrival and unspent cleared gate at each handoff. */
    fun clear(visit: Visit, current: () -> OwnPaceState?) {
        if (busy || step == Step.Clear || !visit.owner.closed) return
        fun selected(): Reading? {
            val actual = confirmed() ?: return null
            val state = current() ?: return null
            if (state.waiting || state.installedFor != target.key || visit.owner.selectedKey() != target.key ||
                state.edit != OwnPace(target.key, edit.after.selection.revision)) return null
            return actual.takeIf { confirmed() == actual }
        }
        busy = true
        try {
            val prior = selected() ?: return
            if (prior.budget?.present == true) {
                step = Step.Withdrawing
                if (!owner.applyIfCurrent(prior) { withdraw(target) }) return
            }
            val remaining = selected() ?: return
            if (remaining.budget?.present != false) return
            val alarmPresent = remaining.installed?.present ?: return
            if (!alarmPresent && remaining.posted?.present != true) return
            step = Step.Cancelling
            owner.applyIfCurrent(remaining) {
                cancel(target, alarmPresent)
                true
            }
        } finally {
            busy = false
        }
    }
}
