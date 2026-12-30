package studio.app.live

import studio.app.live.ArrivalCoordinator.*
import studio.ui.hub.live.LiveSettings.OwnEdit

/** One serial writer retains this intent outside both saves, bound to the last trusted registration. */
internal class OwnPaceCleanup(
    private var target: Registration,
    private val edit: OwnEdit,
    private val observe: () -> Reading?,
    private val owner: Owner,
    private val withdraw: (Owner.Removal) -> Dispatch,
    private val cancel: (Owner.Removal, alarmPresent: Boolean) -> Dispatch,
) {
    enum class Dispatch { Rejected, Unconfirmed, Completed }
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
    class Owner(
        private val retirement: () -> Retirement? = { null },
        private val rearm: () -> Rearm? = { null },
        private val retained: () -> Reading?,
    ) {
        private var claimed = false
        private var pending: Command? = null
        private var rearmed: Slot? = null
        private var latestWake: Registration? = null
        private var uncertainWake: Registration? = null

        /** Ordered dispatcher snapshots exclude the final alarm. After a lost read, start with the withdrawal itself. */
        data class Retirement(
            val removal: Removal,
            val next: Registration,
            val intervening: List<Reading> = emptyList(),
        )

        /** With no pending removal the dispatcher still certifies every intervening wake. */
        data class Rearm(
            val previous: Registration,
            val next: Registration,
            val intervening: List<Reading> = emptyList(),
        )

        /** The command itself is the one-use permit. Neither a title nor a report can recreate it. */
        sealed interface Removal {
            val target: Registration
            fun mutate(effect: () -> Unit): Boolean
            fun cleared(effect: () -> Unit): Boolean
        }

        private enum class Grant { Present, Absent, Missing, Conflict }

        private inner class Command(override val target: Registration, private val expected: Reading) : Removal {
            private val budget = expected.budget?.present == true
            var grantAtRearm = if (budget) Grant.Present else Grant.Absent
                private set
            var attempted = false
                private set
            private var acknowledged = false
            private var dismissal = expected.posted?.present == true

            fun confirmedBy(actual: Reading): Boolean {
                val absent = Slot(target, false)
                if (actual.budget != absent) return false
                return budget || (actual.platform == absent && actual.installed == absent &&
                    (!dismissal || actual.posted == absent))
            }

            fun dispatch(effect: (Removal) -> Dispatch): Boolean {
                val prior = pending
                pending = this
                return when (effect(this)) {
                    Dispatch.Rejected -> {
                        if (!attempted && pending === this) {
                            if (expected.installed?.present == true) {
                                // Nothing was issued. Only this verified alarm can anchor the next early wake.
                                pending = null
                                rearmed = expected.budget
                            } else pending = prior
                        }
                        false
                    }
                    Dispatch.Unconfirmed -> false
                    Dispatch.Completed -> {
                        // A completed alarm removal can leave a separately confirmed post to dismiss.
                        if (!budget && expected.installed?.present == true) dismissal = false
                        attempted
                    }
                }
            }

            private fun observedGrant(before: Reading): Grant {
                val after = retained() ?: return Grant.Missing
                val grant = after.budget ?: return Grant.Conflict
                if (grant.registration != target || after.posted?.registration != target ||
                    after != before.copy(budget = grant, posted = after.posted)) return Grant.Conflict
                return if (grant.present) Grant.Present else Grant.Absent
            }

            override fun mutate(effect: () -> Unit): Boolean = claim { actual ->
                if (pending !== this || attempted || actual.authorized != target.key ||
                    actual.posted?.registration != target) return@claim false
                // A post can arrive during budget withdrawal. It cannot authorize an alarm or post removal.
                val required = if (budget) expected.copy(posted = actual.posted) else expected
                if (actual != required) return@claim false
                attempted = true
                val mutation = runCatching(effect)
                if (budget) {
                    // The reply can be lost after withdrawal but before the next early alarm.
                    grantAtRearm = Grant.Missing
                    try {
                        grantAtRearm = observedGrant(actual)
                    } catch (read: Throwable) {
                        val failure = mutation.exceptionOrNull() ?: throw read
                        if (read !== failure) failure.addSuppressed(read)
                    }
                }
                mutation.getOrThrow()
                true
            }

            override fun cleared(effect: () -> Unit): Boolean = claim { actual ->
                val absent = Slot(target, false)
                if (pending !== this || budget || !attempted || acknowledged || actual.authorized != target.key ||
                    actual.budget != absent || actual.platform != absent || actual.installed != absent ||
                    actual.posted?.registration != target) return@claim false
                acknowledged = true
                effect()
                true
            }
        }

        // A direct wake vetoes a stale report. Only the independent dispatcher can authorize advancement.
        private fun current(duringLookup: Boolean = false): Reading? {
            val actual = retained() ?: return null
            val seen = actual.budget?.registration ?: return actual
            val command = pending
            val target = command?.target ?: rearmed?.registration ?: return actual
            if (seen != target.copy(revision = seen.revision)) return actual
            val uncertain = uncertainWake
            if (uncertain != null && seen.revision <= uncertain.revision &&
                uncertain == seen.copy(revision = uncertain.revision)) return null
            val latest = latestWake
            if (latest != null && seen.revision < latest.revision && latest == seen.copy(revision = latest.revision)) {
                return null
            }
            // A rejected attempt against a different slot cannot disable the first legitimate mutation.
            if (command?.attempted == false && !duringLookup) return actual
            val grant = if (command == null) rearmed?.present == true else command.grantAtRearm == Grant.Present
            if (seen.revision > target.revision && actual.matchesRearm(seen, grant)) latestWake = seen
            return actual
        }

        @Synchronized
        private fun claim(action: (Reading) -> Boolean): Boolean {
            if (claimed) return false
            claimed = true
            return try {
                action(current() ?: return false)
            } finally {
                claimed = false
            }
        }

        fun applyIfCurrent(expected: Reading, effect: () -> Boolean): Boolean = claim { actual ->
            // Selection can advance before the title-indexed slots switch to the new occurrence.
            val target = actual.budget?.registration ?: return@claim false
            if (actual != expected || actual.authorized != target.key || actual.platform?.registration != target ||
                actual.installed?.registration != target || actual.posted?.registration != target) return@claim false
            val current = rearmed
            if (current?.registration?.key == target.key &&
                (current.registration != target || !current.present && actual.budget.present)) return@claim false
            val prior = pending
            if (prior != null && prior.target.key == target.key && !prior.confirmedBy(actual)) return@claim false
            effect()
        }

        private fun Reading.matchesRearm(registration: Registration, grant: Boolean): Boolean {
            val alarm = Slot(registration, true)
            return authorized == registration.key && budget == Slot(registration, grant) &&
                platform == alarm && installed == alarm && posted?.registration == registration
        }

        /** Keep an early rearm on the same occurrence, ID and deadline. Never infer retirement from a new alarm. */
        fun resume(previous: Registration, next: Registration, expected: Reading): Boolean = claim { actual ->
            if (actual != expected || previous.revision < 0 || next.revision <= previous.revision ||
                next != previous.copy(revision = next.revision)) return@claim false
            val command = pending
            val grant = if (command == null) {
                val accepted = rearmed ?: return@claim false
                if (accepted.registration != previous) return@claim false
                accepted.present
            } else {
                if (command.target != previous || command.grantAtRearm == Grant.Conflict) return@claim false
                command.grantAtRearm == Grant.Present
            }
            if (!actual.matchesRearm(next, grant)) return@claim false
            // A lost withdrawal read needs evidence on the original registration, before any wake.
            val first = if (command?.grantAtRearm == Grant.Missing) previous.revision else previous.revision + 1
            val proof = runCatching {
                val steps = if (command == null) {
                    val receipt = rearm() ?: return@runCatching false
                    if (receipt.previous != previous || receipt.next != next) return@runCatching false
                    receipt.intervening
                } else {
                    val receipt = retirement() ?: return@runCatching false
                    if (receipt.removal !== command || receipt.next != next) return@runCatching false
                    receipt.intervening
                }
                steps.size.toLong() == next.revision - first && steps.withIndex().all { (index, reading) ->
                    reading.matchesRearm(previous.copy(revision = first + index), grant)
                }
            }
            // A later alarm can arrive inside either lookup, even if that lookup fails.
            val after = try {
                current(duringLookup = true)
            } catch (read: Throwable) {
                // The lookup may have advanced the alarm. Neither copy can prove this revision is still current.
                uncertainWake = next
                val failure = proof.exceptionOrNull() ?: throw read
                if (failure !== read) failure.addSuppressed(read)
                throw failure
            }
            // A missing or foreign slot cannot rule out a later wake even when both local copies agree.
            if (after?.matchesRearm(next, grant) != true) uncertainWake = next
            if (!proof.getOrThrow() || after != actual) return@claim false
            pending = null
            rearmed = actual.budget
            true
        }

        /** Reserve before dispatch. A throw can leave every retained slot looking unchanged. */
        @Synchronized
        fun remove(target: Registration, expected: Reading, effect: (Removal) -> Dispatch): Boolean {
            if (expected.budget?.registration != target || expected.installed != expected.platform ||
                !applyIfCurrent(expected) { true }) return false
            return Command(target, expected).dispatch(effect)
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
        val budget = actual.budget ?: return null
        val next = budget.registration
        if (next != target) {
            if (busy || !owner.resume(target, next, actual)) return null
            target = next
        }
        if (!owner.applyIfCurrent(actual) { true }) return null
        // An exact absence can veto a stale retry even while another owner has yet to confirm removal.
        val absent = Slot(target, false)
        if (step == Step.Withdrawing && actual.budget == absent) withdrawn = true
        if (step == Step.Cancelling && actual.budget == absent) {
            if (actual.platform == absent || actual.installed == absent) alarmRemoved = true
            if (actual.posted == absent) dismissed = true
        }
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
                if (!owner.remove(target, prior, withdraw)) return
            }
            val remaining = selected() ?: return
            if (remaining.budget?.present != false) return
            val alarmPresent = remaining.installed?.present ?: return
            if (!alarmPresent && remaining.posted?.present != true) return
            step = Step.Cancelling
            owner.remove(target, remaining) { cancel(it, alarmPresent) }
        } finally {
            busy = false
        }
    }
}
