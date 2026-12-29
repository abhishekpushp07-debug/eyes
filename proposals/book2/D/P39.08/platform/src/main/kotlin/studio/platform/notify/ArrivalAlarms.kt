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
        val title = alarm.title
        val wait = active[title] ?: return
        if (wait.alarm != alarm || wait.receiving) return
        if (now < alarm.due) return renew(wait, alarm.due)
        wait.receiving = true
        try {
            cancel(title)
            val shift = askBudget(alarm, now) {
                // Spend before handoff. A delayed, repeated or superseded callback cannot send.
                if (wait.receiving && wait.alarm == alarm && active.remove(title, wait)) wait.send()
            }
            if (shift != null && shift > now && active[title] === wait) {
                renew(wait, shift)
                wait.receiving = false
            }
        } finally {
            if (wait.receiving) active.remove(title, wait)
        }
    }
}
