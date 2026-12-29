package studio.platform.notify

internal enum class ClockChange { Boot, PackageReplaced, Time, Zone }

/** Supply an independent current budget. Only a future quiet-hours shift returns a timestamp. */
internal class ArrivalReceiver(
    private val alarms: ArrivalAlarms,
    private val clock: () -> Long,
    private val askBudget: (ArrivalAlarm, Long, () -> Unit) -> Long?,
) {
    fun receive(alarm: ArrivalAlarm) = alarms.deliver(alarm, clock(), askBudget)

    fun receiveDue(
        trigger: ArrivalAlarm,
        decide: (Map<ArrivalAlarm, () -> Unit>, Long) -> Map<ArrivalAlarm, Long>,
    ) = alarms.dispatch(trigger, clock(), true, decide)

    fun changed(change: ClockChange) = when (change) {
        ClockChange.Boot, ClockChange.PackageReplaced, ClockChange.Time, ClockChange.Zone -> alarms.rearm(clock())
    }
}
