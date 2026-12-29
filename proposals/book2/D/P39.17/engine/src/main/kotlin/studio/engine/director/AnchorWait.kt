package studio.engine.director

import java.time.Instant
import java.time.ZoneId

/** Retain one writer per authorized checkpoint outside both copies. Each selection gets a fresh Visit. */
internal class AnchorWait(
    private val occurrence: Long,
    private val anchor: Anchor,
    private val current: () -> Visit?,
    private val clock: () -> Long,
    private val zone: () -> ZoneId,
    private val effectiveEnd: (Long, Long, Long) -> Long,
    private val available: () -> Boolean,
    private val reveal: () -> Unit,
) {
    data class Anchor(val beforeLine: Int, val minute: Int, val notificationLine: Int)
    class Visit(val owner: AnchorWait)
    class Offer(val minute: Int)
    data class Record(val occurrence: Long, val notificationLine: Int, val untilEpochMs: Long)
    enum class Answer { Wait, Now }

    private val control = GateControl(clock) { if (current()?.owner === this) occurrence else null }
    private var reached = false
    private var offeredTo: Visit? = null
    val saved get() = control.saved
    val record get() = saved?.gate?.let { Record(occurrence, anchor.notificationLine, it.untilEpochMs) }
    val offer get() = offeredTo?.takeIf { it === current() }?.let { Offer(anchor.minute) }

    fun reach(visit: Visit, line: Int, live: Boolean, storyHours: Boolean): GateControl.Result {
        if (reached || !selected(visit) || line != anchor.beforeLine || occurrence <= 0) return GateControl.Result.Held
        val eligible = live && storyHours && line > 0 && anchor.notificationLine > 0 &&
            anchor.minute in 0 until 1440 && next(clock()) != null
        if (!selected(visit)) return GateControl.Result.Held
        reached = true
        if (eligible) {
            offeredTo = visit
            return GateControl.Result.Waiting
        }
        control.begin(occurrence, null, reveal)
        return resume(visit)
    }

    fun answer(visit: Visit, answer: Answer): GateControl.Result {
        if (offeredTo !== visit || !selected(visit)) return GateControl.Result.Held
        if (answer == Answer.Wait) {
            val now = clock()
            val due = next(now)
            if (!selected(visit)) return GateControl.Result.Held
            if (due != null) {
                val gate = GateControl.SetGate(due, GateControl.Reason.StoryHour)
                control.beginTimed(occurrence, gate, now, effectiveEnd, reveal) ?: return GateControl.Result.Held
                offeredTo = null
                return GateControl.Result.Waiting
            }
        }
        close(visit)
        return resume(visit)
    }

    fun close(visit: Visit) {
        if (offeredTo === visit && selected(visit)) {
            offeredTo = null
            control.begin(occurrence, null, reveal)
        }
    }

    fun resume(visit: Visit, intent: GateControl.OpenNow? = null): GateControl.Result {
        if (!selected(visit)) return GateControl.Result.Held
        // A fresh visit after an unanswered offer continues without carrying a wait across the close.
        if (offeredTo != null && offeredTo !== visit) {
            offeredTo = null
            control.begin(occurrence, null, reveal)
        }
        val copy = saved ?: return GateControl.Result.Held
        return control.resume(copy, intent) { available() && selected(visit) }
    }

    private fun selected(visit: Visit) = visit.owner === this && current() === visit

    // First occurrence in a fold, first valid instant after a gap. Grace can cross midnight.
    private fun next(now: Long): Long? {
        val instant = Instant.ofEpochMilli(now)
        val localZone = zone()
        val date = instant.atZone(localZone).toLocalDate()
        fun at(day: Long): Instant {
            val local = date.plusDays(day).atTime(anchor.minute / 60, anchor.minute % 60)
            val transition = localZone.rules.getTransition(local)
            return if (transition?.isGap == true) transition.instant else local.atZone(localZone).toInstant()
        }
        val today = at(0)
        val previous = if (instant < today) at(-1) else today
        if (instant <= previous.plusSeconds(1800)) return null
        val due = if (instant < today) today else at(1)
        return if (due > Instant.ofEpochMilli(Long.MAX_VALUE)) null else due.toEpochMilli()
    }
}
