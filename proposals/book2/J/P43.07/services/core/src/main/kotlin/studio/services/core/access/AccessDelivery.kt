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

data class RequiredFile(val unit: UnitId, val bytes: Long)

/** The selected pack, its ordered manifest and local observations all belong to one revision. */
data class ChapterDelivery(
    val unit: UnitId,
    val required: List<RequiredFile>,
    val states: Map<UnitId, DeliveryState>,
    val verified: Set<UnitId>,
    val appTooOld: Boolean,
    val released: Boolean,
    val owned: Boolean,
    val bytesToFree: Long,
)

enum class AccessBlock : NoNextReason { SelectionMismatch, PreviousChapterIncomplete, NotOwned, InvalidManifest }

private fun AccessPolicy.blocked(
    title: TitleSnapshot,
    selected: UnitId,
    completed: Set<Pair<String, Int>>,
    unit: UnitId,
    appTooOld: Boolean,
    released: Boolean,
): EpisodeAccess? = when {
    title.handover is Handover.NoNext -> access(title)
    unit != selected -> EpisodeAccess.Unavailable(AccessBlock.SelectionMismatch)
    selected.chapter > 1 && completed.none { it.first == selected.title && it.second == selected.chapter - 1 } ->
        EpisodeAccess.Unavailable(AccessBlock.PreviousChapterIncomplete)
    appTooOld -> NeedsAppUpdate
    !released -> NotReleased
    else -> null
}

/** Evaluate the whole chapter. Bytes received and transport installation alone never prove verification. */
fun AccessPolicy.access(
    title: TitleSnapshot,
    selected: UnitId,
    completed: Set<Pair<String, Int>>,
    chapter: ChapterDelivery,
): EpisodeAccess = with(chapter) {
    blocked(title, selected, completed, unit, appTooOld, released)?.let { return it }
    if (!owned) return EpisodeAccess.Unavailable(AccessBlock.NotOwned)
    val invalid = EpisodeAccess.Unavailable(AccessBlock.InvalidManifest)
    if (bytesToFree < 0 || required.none { it.unit == selected }) return invalid
    // Do not inherit arbitrary comparators from the caller's sorted collections.
    val observed = states.toMap()
    val checked = verified.toHashSet()
    val names = hashSetOf<String>()
    var total = 0L
    var done = 0L
    var first: DeliveryState? = null
    for ((id, bytes) in required) {
        if (id.title != selected.title || id.chapter != selected.chapter || id.version != selected.version ||
            !names.add(id.file) || bytes < 0 || bytes > Long.MAX_VALUE - total) return invalid
        total += bytes
        val state = observed[id] ?: DeliveryState.NotInstalled(bytes)
        if (state == DeliveryState.Installed && id in checked) {
            done += bytes
            continue
        }
        if (first == null) first = state
        when (state) {
            is DeliveryState.Downloading -> {
                if (state.total != bytes) return invalid
                done += state.done
            }
            DeliveryState.Installed -> done += bytes
            else -> Unit
        }
    }
    if (first == null) return access(title)
    val remaining = total - done
    val state = when (first) {
        is DeliveryState.NotInstalled -> DeliveryState.NotInstalled(remaining)
        DeliveryState.Pending, DeliveryState.Installed, is DeliveryState.Downloading ->
            DeliveryState.Downloading(done, total)
        else -> first
    }
    answer(title, state, remaining, bytesToFree)
}

/** The engine supplies the selected unit after ownership checks. Reading delivery cannot grant completion. */
fun AccessPolicy.access(
    title: TitleSnapshot,
    selected: UnitId,
    completed: Set<Pair<String, Int>>,
    delivery: AccessDelivery,
): EpisodeAccess {
    blocked(title, selected, completed, delivery.unit, delivery.appTooOld, delivery.released)?.let { return it }
    return answer(title, delivery.state, delivery.bytes, delivery.bytesToFree)
}

private fun AccessPolicy.answer(
    title: TitleSnapshot,
    state: DeliveryState,
    bytes: Long,
    bytesToFree: Long,
): EpisodeAccess {
    if (state != DeliveryState.Installed && bytesToFree > 0) return StorageFull(bytesToFree)
    return when (state) {
        is DeliveryState.NotInstalled -> NeedsDownload(state.bytes)
        DeliveryState.Pending -> Downloading(0f)
        is DeliveryState.Downloading ->
            Downloading(if (state.total == 0L) 0f else (state.done.toDouble() / state.total).toFloat())
        DeliveryState.WaitingForWifi -> WaitingForWifi
        DeliveryState.NeedsConfirmation -> NeedsConfirmation
        is DeliveryState.Failed -> NeedsDownload(bytes)
        DeliveryState.Installed -> access(title)
    }
}
