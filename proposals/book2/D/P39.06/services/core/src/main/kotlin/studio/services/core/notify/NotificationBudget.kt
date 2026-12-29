package studio.services.core.notify

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import studio.services.core.access.CadenceMath.effectiveEnd
import studio.services.core.access.CadenceMath.firstInstant

sealed interface BudgetVerdict {
    data object Post : BudgetVerdict
    // Advisory only. A shifted wake needs fresh authority and a fresh budget decision.
    data class Shift(val toEpochMs: Long) : BudgetVerdict
    data object Drop : BudgetVerdict
}

enum class Kind { Arrival, StoryHour }

data class QuietHours(val start: LocalTime, val end: LocalTime) {
    init { require(start != end) }
}

data class Posted(
    val title: String,
    val kind: Kind,
    val epochMs: Long,
    val localDay: LocalDate,
    val chosenNight: LocalDate? = null,
)

data class Candidate(
    val title: String,
    val kind: Kind,
    val quiet: QuietHours,
    val notificationsEnabled: Boolean,
    val storyHours: Boolean = false,
    val chosenNight: LocalDate? = null,
)

/** Evaluate a simultaneous batch. The returned verdicts follow the caller's order. */
object NotificationBudget {
    fun decide(
        nowEpochMs: Long,
        zone: ZoneId,
        history: List<Posted>,
        candidates: List<Candidate>,
    ): List<BudgetVerdict> {
        // A story charge without its chosen night cannot safely be projected after travel.
        if (history.any { it.title.isBlank() || (it.kind == Kind.StoryHour) != (it.chosenNight != null) }) {
            return List(candidates.size) { BudgetVerdict.Drop }
        }
        val now = Instant.ofEpochMilli(nowEpochMs)
        val today = now.atZone(zone).toLocalDate()
        // A zone change must not erase a charge or count a single attempt twice.
        val todayPosts = history.filter {
            it.localDay == today || Instant.ofEpochMilli(it.epochMs).atZone(zone).toLocalDate() == today
        }
        var remaining = 3 - todayPosts.size
        val arrivals = todayPosts.filter { it.kind == Kind.Arrival }.mapTo(mutableSetOf()) { it.title }
        val stories = mutableSetOf<String>()
        val answers = MutableList<BudgetVerdict>(candidates.size) { BudgetVerdict.Drop }

        // Stable order inside a kind. Only an actual Post reserves a slot.
        val order = candidates.indices.sortedBy { candidates[it].kind != Kind.Arrival }
        for (index in order) {
            if (remaining <= 0) break
            val candidate = candidates[index]
            if (!candidate.notificationsEnabled) continue
            val quiet = candidate.quiet
            val startsToday = firstInstant(today.atTime(quiet.start), zone)
            val night = if (now < startsToday) today.minusDays(1) else today
            val start = firstInstant(night.atTime(quiet.start), zone)
            val endDate = if (quiet.start > quiet.end) night.plusDays(1) else night
            val end = firstInstant(endDate.atTime(quiet.end), zone)
            val inQuiet = now >= start && now < end
            val title = candidate.title
            when (candidate.kind) {
                Kind.Arrival -> {
                    if (!arrivals.add(title)) continue
                    if (inQuiet) {
                        answers[index] = BudgetVerdict.Shift(end.toEpochMilli())
                        continue
                    }
                }
                Kind.StoryHour -> {
                    if (!inQuiet || !candidate.storyHours || candidate.chosenNight != night) continue
                    if (history.any {
                        it.title == title && it.kind == Kind.StoryHour &&
                            (it.chosenNight == night || it.epochMs in start.toEpochMilli() until end.toEpochMilli())
                    }) continue
                    if (!stories.add(title)) continue
                }
            }
            answers[index] = BudgetVerdict.Post
            remaining--
        }
        return answers
    }
}

/** One serialized issuer outside both restorable copies. Only trusted new waits advance the watermark. */
class RetainedBudget {
    data class Wake(
        val id: Long,
        val title: String,
        val kind: Kind,
        val due: Long,
        val chosenNight: LocalDate? = null,
        val revision: Long = 0,
    )
    class Grant internal constructor()
    private class Slot(var wake: Wake, val send: () -> Unit, val setAt: Long?) {
        val until = wake.due
        var grant: Grant? = null
    }

    private var retired = false
    private var dispatching = false
    private var high = 0L
    private val slots = mutableMapOf<Long, Slot>()
    private val history = mutableListOf<Posted>()

    fun schedule(wake: Wake, send: () -> Unit): Boolean = register(wake, null, send)

    fun scheduleArrival(wake: Wake, setAt: Long, send: () -> Unit): Boolean =
        wake.kind == Kind.Arrival && setAt <= wake.due && register(wake, setAt, send)

    private fun register(wake: Wake, setAt: Long?, send: () -> Unit): Boolean {
        if (wake.revision != 0L) return false
        if (retired || wake.id <= high || wake.title.isBlank()) return false
        if ((wake.kind == Kind.StoryHour) != (wake.chosenNight != null)) return false
        high = wake.id
        slots[wake.id] = Slot(wake, send, setAt)
        return true
    }

    /** Writer only. Mirror an early retry or clock change using the same clock sample as the alarm host. */
    fun rearmArrival(current: Wake, now: Long, clockChanged: Boolean): Wake? {
        val slot = slots[current.id] ?: return null
        val setAt = slot.setAt ?: return null
        if (slot.wake != current || dispatching || current.revision == Long.MAX_VALUE) return null
        if (!clockChanged && now >= current.due) return null
        val due = if (clockChanged) minOf(current.due, effectiveEnd(setAt, slot.until, now)) else current.due
        slot.grant = null
        slot.wake = current.copy(due = due, revision = current.revision + 1)
        return slot.wake
    }

    // Trusted live authorization only. A snapshot carries no grant.
    fun authorize(wake: Wake): Grant? {
        val slot = slots[wake.id] ?: return null
        if (slot.wake != wake || slot.grant != null) return null
        return Grant().also { slot.grant = it }
    }

    fun withdraw(id: Long) {
        slots.remove(id)
    }

    // The independent writer must retire on any gap or ambiguity in its own charge history.
    fun retire() {
        retired = true
        slots.clear()
    }

    data class Attempt(val wake: Wake, val grant: Grant?, val current: Candidate?)

    /** Submit all simultaneous wakes together. Null means no decision, including stale or withdrawn authority. */
    fun fireDue(attempts: List<Attempt>, now: Long, zone: ZoneId): List<BudgetVerdict?> {
        if (retired || dispatching) return List(attempts.size) { null }
        dispatching = true
        try {
            val batch = attempts.toList()
            val answers = MutableList<BudgetVerdict?>(batch.size) { null }
            // A single occurrence cannot carry conflicting live settings. Require a fresh selection.
            val shifted = mutableSetOf<String>()
            val counts = batch.groupingBy { it.wake.id }.eachCount()
            for (i in batch.indices.sortedBy { batch[it].wake.kind != Kind.Arrival }) {
                val attempt = batch[i]
                if (counts[attempt.wake.id] != 1) {
                    val slot = slots[attempt.wake.id]
                    if (slot != null && slot.grant === attempt.grant) slot.grant = null
                    continue
                }
                // Check each grant at handoff, since a preceding callback may withdraw a later wake.
                answers[i] = settle(attempt.wake, attempt.grant, now, zone, attempt.current, shifted)
                if (answers[i] is BudgetVerdict.Shift) shifted += attempt.wake.title
            }
            return answers
        } finally {
            dispatching = false
        }
    }

    fun fire(wake: Wake, grant: Grant?, now: Long, zone: ZoneId, current: Candidate?): BudgetVerdict? =
        if (dispatching) null else settle(wake, grant, now, zone, current)

    private fun settle(
        wake: Wake,
        grant: Grant?,
        now: Long,
        zone: ZoneId,
        current: Candidate?,
        shifted: Set<String> = emptySet(),
    ): BudgetVerdict? {
        val slot = slots[wake.id] ?: return null
        if (slot.wake != wake || grant == null || slot.grant !== grant || now < wake.due) return null
        slot.grant = null
        if (current == null || current.title != wake.title || current.kind != wake.kind ||
            (wake.kind == Kind.StoryHour && current.chosenNight != wake.chosenNight)
        ) return null
        val verdict = if (wake.kind == Kind.Arrival && wake.title in shifted) {
            BudgetVerdict.Drop
        } else {
            NotificationBudget.decide(now, zone, history, listOf(current)).single()
        }
        if (verdict is BudgetVerdict.Shift) {
            if (wake.revision == Long.MAX_VALUE) {
                slots.remove(wake.id)
                return BudgetVerdict.Drop
            }
            val revision = if (slot.setAt == null) wake.revision else wake.revision + 1
            slot.wake = wake.copy(due = verdict.toEpochMs, revision = revision)
            return verdict
        }
        slots.remove(wake.id)
        if (verdict == BudgetVerdict.Post) {
            // Charge before handoff. An ambiguous submission stays spent even if the receiver throws.
            val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            history += Posted(wake.title, wake.kind, now, day, wake.chosenNight)
            slot.send()
        }
        return verdict
    }
}
