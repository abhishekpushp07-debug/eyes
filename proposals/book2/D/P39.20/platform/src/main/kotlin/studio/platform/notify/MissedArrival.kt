package studio.platform.notify

/** Serialize lifecycle and alarms. The optional internal logger must be synchronous, nonthrowing and non-reentrant. */
internal class MissedArrival(
    private val alarms: ArrivalAlarms,
    private val reconcile: () -> Unit,
    private val current: (ArrivalAlarm) -> Boolean,
    private val dispatch: (ArrivalAlarm) -> Unit,
    private val internalLateMs: ((Long) -> Unit)? = null,
) {
    private var visible = false

    fun foreground() {
        visible = true
        reconcile()
    }

    fun background() {
        visible = false
    }

    /** A foreground alarm can clear the wait but must never enter the posting path. */
    fun received(alarm: ArrivalAlarm, atEpochMs: Long) {
        if (!current(alarm)) return
        val delay = if (atEpochMs <= alarm.due) 0L else atEpochMs - alarm.due
        internalLateMs?.invoke(if (delay < 0) Long.MAX_VALUE else delay)
        if (!visible) return dispatch(alarm)
        reconcile()
        // An early wake consumed the registration. Renew only if reconciliation kept this exact alarm.
        if (atEpochMs < alarm.due && current(alarm)) {
            alarms.deliver(alarm, atEpochMs) { _, _, _ -> null }
        }
    }

    enum class Screen { AppNotifications, ArrivalChannel }
    data class Settings(val line: String, val button: String, val target: Screen)

    /** Called only by the live settings page with the current system flags and localized labels. */
    fun settings(
        appEnabled: Boolean,
        channelEnabled: Boolean,
        appOff: String,
        channelOff: String,
        openSettings: String,
    ): Settings? = when {
        !appEnabled -> Settings(appOff, openSettings, Screen.AppNotifications)
        !channelEnabled -> Settings(channelOff, openSettings, Screen.ArrivalChannel)
        else -> null
    }
}

/** Retain one link per issued alarm outside both saves. Only a new trusted schedule can create one. */
internal class ArrivalLink<W : Any>(
    private val occurrence: Long,
    private val issued: ArrivalAlarm,
) {
    // The app supplies a fresh wake from the independently validated journal, never from the broadcast.
    class Pending<W>(val occurrence: Long, val title: String, val due: Long, val wake: W, val spent: Boolean)

    private var latest = issued
    private enum class State { Ready, Checking, Spent, Removing, RetryRemoval, Cancelled }
    private var state = State.Ready

    /** Both retained projections must identify the same revision. A quiet shift may move only the alarm. */
    private fun matches(authorized: Long?, registered: ArrivalAlarm?, budget: ArrivalAlarm?): Boolean {
        if (occurrence <= 0 || authorized != occurrence || registered == null || registered != budget ||
            issued.id <= 0 || issued.revision != 0L || registered.id != issued.id || registered.title != issued.title ||
            registered.revision < latest.revision || (registered.revision == latest.revision && registered != latest)
        ) return false
        latest = registered
        return true
    }

    fun resolve(
        alarm: ArrivalAlarm,
        authorized: Long?,
        pending: Pending<W>?,
        registered: ArrivalAlarm?,
        budget: ArrivalAlarm?,
    ): W? {
        if ((state != State.Ready && state != State.Checking) || pending == null ||
            pending.occurrence != occurrence || pending.spent || pending.title != issued.title ||
            pending.due != issued.due || alarm != registered || !matches(authorized, registered, budget)) return null
        return pending.wake
    }

    /** The writer has confirmed closure. Retire delivery before attempting the exact alarm and budget removal. */
    fun cancel(
        authorized: Long?,
        registered: ArrivalAlarm?,
        budget: ArrivalAlarm?,
        remove: (ArrivalAlarm) -> Boolean,
    ): Boolean {
        if (state == State.Removing || state == State.Cancelled || registered == null ||
            !matches(authorized, registered, budget)) return false
        state = State.Removing
        try {
            if (!remove(registered)) return false
            state = State.Cancelled
            return true
        } finally {
            if (state == State.Removing) state = State.RetryRemoval
        }
    }

    /** Invoke synchronously inside the charged budget callback. Uncertain spends never retry. */
    fun release(wake: W, current: () -> W?, spend: (W) -> Boolean, post: () -> Unit) {
        if (state != State.Ready) return
        state = State.Checking
        try {
            if (current() !== wake || state != State.Checking) return
            state = State.Spent
            if (spend(wake) && state == State.Spent) post()
        } finally {
            if (state == State.Checking) state = State.Spent
        }
    }
}
