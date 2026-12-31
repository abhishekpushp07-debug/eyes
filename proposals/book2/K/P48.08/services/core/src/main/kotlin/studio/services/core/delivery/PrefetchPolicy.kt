package studio.services.core.delivery

import studio.services.core.delivery.PrefetchPolicy.Asset
import studio.services.core.delivery.PrefetchPolicy.Decision
import studio.services.core.delivery.PrefetchPolicy.Facts
import studio.services.core.delivery.PrefetchPolicy.FileKey
import studio.services.core.delivery.PrefetchPolicy.Network
import studio.services.core.delivery.PrefetchPolicy.Status
import studio.services.core.delivery.PrefetchPolicy.Transfer
import studio.services.core.delivery.PrefetchPolicy.Trigger

private fun FileKey.isVideoUnit() =
    chapter > 0 && name == "video_$chapter" && title.isNotBlank() && version.isNotBlank()

/** Advisory only, after the ordinary one-ahead decision. The catalogue contains required files only. */
fun PrefetchPolicy.videoDecision(
    facts: Facts,
    companion: Asset?,
    wifi: Boolean,
    lite: Boolean,
    active: Transfer? = null,
): Decision = with(facts) {
    if (active != null) {
        if (!active.file.isVideoUnit()) return Decision.Idle
        // The reserved companion namespace stays optional even if a coordinator marks it current.
        if (active.current || active.file != companion?.key) return Decision.CancelPartial(active.file)
    }
    val key = companion?.key ?: return Decision.Idle
    if (!key.isVideoUnit()) return Decision.Idle
    val event = when (trigger) {
        Trigger.Entered -> ready(facts)
        Trigger.Finished, Trigger.ForegroundBetweenChapters ->
            completed.any { it.first == title && it.second == chapter }
        Trigger.CurrentRequested, Trigger.Retry -> false
    }
    val required = catalogue[key.chapter].orEmpty()
    val eligible = event && chapter in 1 until Int.MAX_VALUE && key.chapter == chapter + 1 &&
        key.title == title && (chapter == 1 || completed.any { it.first == title && it.second == chapter - 1 }) &&
        catalogue.values.all { files -> files.all { it.key.title == title && it.key.version == key.version } } &&
        required.isNotEmpty() && required.distinctBy { it.key.name }.size == required.size && required.all {
            it.status == Status.Verified && it.key.chapter == key.chapter &&
                it.key.name.isNotBlank() && !it.key.name.startsWith("video_")
        } && !lite && wifi && network == Network.Unmetered && companion.fits && active?.fits != false
    return when {
        active != null && (!eligible || companion.status !in listOf(Status.Missing, Status.Staged)) ->
            Decision.CancelPartial(key)
        active == null && eligible && companion.status == Status.Missing -> Decision.Fetch(key, current = false)
        else -> Decision.Idle
    }
}

/** Select an optional eviction before touching required units. Only verified installations are candidates. */
fun PrefetchPolicy.firstVideoToDrop(installed: List<Asset>, needRoom: Boolean): FileKey? =
    if (needRoom) installed.firstOrNull { it.status == Status.Verified && it.key.isVideoUnit() }?.key else null
