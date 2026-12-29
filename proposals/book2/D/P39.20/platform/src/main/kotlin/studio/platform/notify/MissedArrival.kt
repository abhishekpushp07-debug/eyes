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
