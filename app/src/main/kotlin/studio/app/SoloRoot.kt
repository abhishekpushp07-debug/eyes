package studio.app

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
