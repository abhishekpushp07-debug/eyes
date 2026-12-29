package studio.ui.hub.live

import studio.engine.session.EpisodeHandover
import studio.services.core.access.AccessPolicy
import studio.services.core.access.SelectionDelivery
import studio.services.core.access.access

/** Bind one page and selection under the writer. Retire both on restore, replacement or uncertainty. */
fun deliveryRow(
    page: Visit,
    view: SelectionDelivery,
    policy: AccessPolicy,
    current: (Visit) -> SelectionDelivery?,
    formatDayAndTime: (Long) -> String,
    sendOpenNow: (SelectionDelivery) -> Unit,
): WaitingRow {
    var retired = false
    var displayed: Visit? = null
    fun read(): Visit? {
        if (retired) return null
        if (page.surface != Surface.TitlePage || page.title != view.key.title.value) return null
        when (view.source.handover) {
            is EpisodeHandover.Available, is EpisodeHandover.PackMissing ->
                if (page.completedEpisode < 0 || view.key.episode - 1 != page.completedEpisode) return null
            EpisodeHandover.SeasonComplete, EpisodeHandover.EngineTooOld -> Unit
        }
        val answer = policy.access(view) { current(page) }
        if (answer == null) {
            retired = true
            return null
        }
        displayed?.takeIf { it.access == answer }?.let { return it }
        return Visit(page.title, page.surface, page.completedEpisode, answer, page.cadence, page.permission)
            .also { displayed = it }
    }
    return WaitingRow(::read, formatDayAndTime) { sendOpenNow(view) }
}
