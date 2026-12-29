package studio.app

import kotlinx.coroutines.launch
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.kernel.TitleId
import studio.script.model.pack.TitlePack

/** Solo installations never restore a stale selection from a previous studio installation. */
internal fun initialRoot(
    solo: TitleId?,
    savedId: String?,
): RootState = if (solo != null) RootState.Booting(solo) else RootState.restore(savedId)

internal fun TitlePack.nextEpisode(frame: SessionState): Int? {
    if (frame.status != SessionStatus.EPISODE_ENDED) return null
    val key = frame.episode
    val season = manifest.seasons.firstOrNull { it.id == key.season } ?: return null
    return key.episode.inc().takeIf { next -> season.episodes.any { it.number == next } }
}

internal fun RootHost.leaveTitle(finish: () -> Unit) {
    val frame = (state.value as? RootState.InTitle)?.session?.state?.value
    val id = solo
    if (id == null) {
        return exit { if (frame?.status == SessionStatus.EPISODE_ENDED) detail.value = frame.episode.title }
    }
    val next = frame?.let { title.value?.nextEpisode(it) }
    exit { if (next == null) finish() else goOn(id) }
}

/** An invited player is asked about the episode that is behind him before the next one begins. */
private fun RootHost.goOn(id: TitleId) {
    val asked = graph.panel?.ask(id) ?: return open(id)
    scope.launch {
        asked.join()
        open(id)
    }
}
