package studio.services.core.access

import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId

data class NeedsDownload(val bytes: Long) : EpisodeAccess
data class Downloading(val fraction: Float) : EpisodeAccess
data object WaitingForWifi : EpisodeAccess
data object NeedsConfirmation : EpisodeAccess
data class StorageFull(val bytesToFree: Long) : EpisodeAccess
data object NotReleased : EpisodeAccess
data object NeedsAppUpdate : EpisodeAccess

/** The coordinator supplies the exact version and whole-unit verification state from one local snapshot. */
data class AccessDelivery(
    val unit: UnitId,
    val state: DeliveryState,
    val bytes: Long,
    val appTooOld: Boolean,
    val released: Boolean,
    val bytesToFree: Long,
) {
    init { require(bytes >= 0 && bytesToFree >= 0) }
}

// Local reasons until the engine's handover and selection types are available.
enum class AccessBlock : NoNextReason { SelectionMismatch, PreviousChapterIncomplete }

/** The engine supplies the selected unit after ownership checks. Reading delivery cannot grant completion. */
fun AccessPolicy.access(
    title: TitleSnapshot,
    selected: UnitId,
    completed: Set<Pair<String, Int>>,
    delivery: AccessDelivery,
): EpisodeAccess {
    if (title.handover is Handover.NoNext) return access(title)
    if (delivery.unit != selected) return EpisodeAccess.Unavailable(AccessBlock.SelectionMismatch)
    if (selected.chapter > 1 && completed.none { it.first == selected.title && it.second == selected.chapter - 1 }) {
        return EpisodeAccess.Unavailable(AccessBlock.PreviousChapterIncomplete)
    }
    if (delivery.appTooOld) return NeedsAppUpdate
    if (!delivery.released) return NotReleased
    val state = delivery.state

    if (state != DeliveryState.Installed && delivery.bytesToFree > 0) return StorageFull(delivery.bytesToFree)
    return when (state) {
        is DeliveryState.NotInstalled -> NeedsDownload(state.bytes)
        DeliveryState.Pending -> Downloading(0f)
        is DeliveryState.Downloading ->
            Downloading(if (state.total == 0L) 0f else (state.done.toDouble() / state.total).toFloat())
        DeliveryState.WaitingForWifi -> WaitingForWifi
        DeliveryState.NeedsConfirmation -> NeedsConfirmation
        is DeliveryState.Failed -> NeedsDownload(delivery.bytes)
        DeliveryState.Installed -> access(title)
    }
}
