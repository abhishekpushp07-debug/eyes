package studio.platform.notify

/** An alarm carries no message or authorization. The host replaces alarms by title. */
internal data class ArrivalAlarm(val id: Long, val title: String, val due: Long, val revision: Long = 0)

/** Retained by the serialized writer outside both restorable copies. Only a new wait advances high. */
internal class ArrivalAlarms(
    private val notifier: SystemNotifierImpl,
    private val effectiveEnd: (Long, Long, Long) -> Long,
    private val setAndAllowWhileIdle: (ArrivalAlarm) -> Unit,
    private val cancel: (String) -> Unit,
) {
    private class Wait(
        var alarm: ArrivalAlarm,
        val setAt: Long,
        val until: Long,
        val send: () -> Unit,
        var receiving: Boolean = false,
    )

    private var high = 0L
    private val active = mutableMapOf<String, Wait>()

    fun schedule(id: Long, arrival: ArrivalNotification, setAt: Long, until: Long): Boolean {
        val title = arrival.titleId
        if (id <= high || title.isBlank() || until < setAt) return false
        val alarm = ArrivalAlarm(id, title, until)
        val wait = Wait(alarm, setAt, until, notifier.schedule(arrival))
        high = id
        active[title] = wait
        setAndAllowWhileIdle(alarm)
        return true
    }

    fun opened(title: String) {
        active.remove(title)
        cancel(title)
        notifier.opened(title)
    }

    private fun renew(wait: Wait, due: Long) {
        wait.alarm = wait.alarm.copy(due = due, revision = wait.alarm.revision + 1)
        setAndAllowWhileIdle(wait.alarm)
    }

    fun rearm(now: Long) {
        for (wait in active.values) {
            if (wait.receiving) continue
            val cap = effectiveEnd(wait.setAt, wait.until, now)
            // Reconsider a quiet-hours shift under current settings. Never extend an earlier registration.
            renew(wait, minOf(wait.alarm.due, cap))
        }
    }

    fun deliver(alarm: ArrivalAlarm, now: Long, askBudget: (ArrivalAlarm, Long, () -> Unit) -> Long?) {
        dispatch(alarm, now, false) { batch, at ->
            val shift = askBudget(alarm, at, batch.getValue(alarm))
            if (shift == null) emptyMap() else mapOf(alarm to shift)
        }
    }

    /** One live trigger selects all due titles. The budget owner supplies shifts keyed by exact alarm. */
    fun dispatch(
        trigger: ArrivalAlarm,
        now: Long,
        together: Boolean,
        decide: (Map<ArrivalAlarm, () -> Unit>, Long) -> Map<ArrivalAlarm, Long>,
    ) {
        val first = active[trigger.title] ?: return
        if (first.alarm != trigger || first.receiving) return
        if (now < trigger.due) return renew(first, trigger.due)
        val due = if (together) {
            active.values.filter { !it.receiving && it.alarm.due <= now }.sortedBy { it.alarm.id }
        } else listOf(first)
        val releases = due.associate { wait ->
            val alarm = wait.alarm
            wait.receiving = true
            val release: () -> Unit = {
                // Spend before handoff. A replacement, opening or earlier revision invalidates this callback.
                if (wait.receiving && wait.alarm == alarm && active.remove(alarm.title, wait)) wait.send()
            }
            alarm to release
        }
        try {
            for (wait in due) cancel(wait.alarm.title)
            val shifts = decide(releases, now)
            for (wait in due) {
                val title = wait.alarm.title
                val shift = shifts[wait.alarm] ?: continue
                if (shift > now && active[title] === wait) {
                    renew(wait, shift)
                    wait.receiving = false
                }
            }
        } finally {
            for (wait in due) {
                if (wait.receiving) active.remove(wait.alarm.title, wait)
                wait.receiving = false
            }
        }
    }
}
