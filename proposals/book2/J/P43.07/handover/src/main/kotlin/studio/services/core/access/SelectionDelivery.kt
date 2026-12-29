package studio.services.core.access

import studio.engine.session.EpisodeHandover
import studio.engine.world.EpisodeKey
import studio.services.core.delivery.UnitId

/** This immutable-by-contract writer snapshot is retired on any policy, disk or checkpoint change. */
class SelectionDelivery(
    val source: SelectedEpisode,
    val key: EpisodeKey,
    val pack: UnitId,
    val completed: Set<EpisodeKey>,
    val chapter: ChapterDelivery,
)

/** A display answer only. Installation and recovery require a new authoritative observation. */
fun AccessPolicy.access(view: SelectionDelivery, current: () -> SelectionDelivery?): EpisodeAccess? {
    val observed = view.source
    if (current() !== view || observed.selection <= 0 || observed.revision < 0 || observed.occurrence <= 0) return null
    val target = when (val handover = observed.handover) {
        EpisodeHandover.EngineTooOld -> return NeedsAppUpdate.takeIf { current() === view }
        EpisodeHandover.SeasonComplete -> return EpisodeAccess.Unavailable(EngineStop.SeasonComplete)
            .takeIf { current() === view }
        is EpisodeHandover.PackMissing -> handover.key
        is EpisodeHandover.Available -> handover.key
    }
    if (view.key != target || view.pack.title != target.title.value || view.pack.chapter != target.episode) return null
    val completed = view.completed.filter { it.season == target.season }.map { it.title.value to it.episode }.toSet()
    val missing = observed.handover as? EpisodeHandover.PackMissing
    val title = TitleSnapshot(missing?.let { Handover.NoNext(EngineStop.PackMissing(it)) } ?: Handover.Next,
        observed.pace, observed.gate)
    val facts = if (missing == null) title else title.copy(handover = Handover.Next, pace = Pace.Own)
    val answer = access(facts, view.pack, completed, view.chapter)
    if (current() !== view) return null
    return if (missing != null && answer == EpisodeAccess.Ready) access(title) else answer
}
