package studio.services.core.access

import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.StateFlow
import studio.services.core.config.Config
import studio.services.core.config.EpisodeKey
import studio.services.core.delivery.UnitId
import studio.services.core.pay.Entitlements
import studio.services.core.pay.InProgress
import studio.services.core.pay.RevokePolicy

/** Read only the verified cache. Replace this binding on profile, season or save changes. */
class AccessConfig(
    private val appVersion: Int,
    private val cached: StateFlow<Config>,
    catalogue: Map<UnitId, Release>,
    private val nowEpochMs: () -> Long,
) {
    data class Release(val key: EpisodeKey, val titleDateEpochMs: Long?)
    private val releases = catalogue.toMap()

    /** The writer captures these together for this binding. Retired snapshots cannot cross visits. */
    inner class Progress(
        completed: Set<Pair<String, Int>>,
        internal val inProgress: InProgress?,
        internal val revocation: RevokePolicy? = null,
    ) {
        internal val binding = this@AccessConfig
        internal val completed = completed.toSet()
    }

    // Keep the dated variant local until the shared P43.07 singleton and all its consumers migrate together.
    data class NotReleased(val dateEpochMs: Long?) : EpisodeAccess {
        fun displayDate(format: DateFormat = DateFormat.getDateInstance()): String? =
            dateEpochMs?.let { format.format(Date(it)) }
    }

    /** delivery.released is the build's eligibility. A date can delay it and cannot grant it. */
    fun access(
        title: TitleSnapshot,
        selected: UnitId,
        progress: Progress,
        delivery: AccessDelivery,
        ownership: Entitlements,
    ): EpisodeAccess {
        if (progress.binding !== this) return EpisodeAccess.Unavailable(AccessBlock.SelectionMismatch)
        val config = cached.value
        val now = nowEpochMs()
        val release = releases[selected]
        val date = release?.let { config.delayed(it.key, it.titleDateEpochMs) ?: config.release[it.key] }
        val play = progress.inProgress?.takeIf { it.identity != null }
        val current = play?.unit
        val started = (current != null && current.title == selected.title && current.chapter == selected.chapter) ||
            (selected.title to selected.chapter) in progress.completed
        val facts = delivery.copy(
            appTooOld = delivery.appTooOld || (!started && appVersion < config.minVersion),
            released = delivery.released && release != null && (date == null || now >= date),
        )
        val policy = AccessPolicy { now }
        val answer = progress.revocation?.access(policy, title, selected, progress.completed, facts, ownership, play)
            ?: policy.access(title, selected, progress.completed, facts, ownership)
        return if (answer == studio.services.core.access.NotReleased) NotReleased(date) else answer
    }
}
