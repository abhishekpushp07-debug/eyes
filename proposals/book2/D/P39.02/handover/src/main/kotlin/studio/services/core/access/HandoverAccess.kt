package studio.services.core.access

import studio.engine.session.EpisodeHandover

/** A writer-owned observation. Replace on every selection, checkpoint, restore, pack or policy change. */
class SelectedEpisode(
    val selection: Long,
    val revision: Long,
    val occurrence: Long,
    val handover: EpisodeHandover,
    val pace: Pace,
    val gate: Gate?,
)

sealed interface EngineStop : NoNextReason {
    data object SeasonComplete : EngineStop
    data object EngineTooOld : EngineStop
    data class PackMissing(val source: EpisodeHandover.PackMissing) : EngineStop
}

/** Under the writer, current returns the independently confirmed observation or null to hold. Never starts play. */
fun AccessPolicy.access(observed: SelectedEpisode, current: () -> SelectedEpisode?): EpisodeAccess? {
    if (observed.selection <= 0 || observed.revision < 0 || observed.occurrence <= 0) return null
    if (current() !== observed) return null
    val outcome = when (val value = observed.handover) {
        is EpisodeHandover.Available -> Handover.Next
        is EpisodeHandover.PackMissing -> Handover.NoNext(EngineStop.PackMissing(value))
        EpisodeHandover.EngineTooOld -> Handover.NoNext(EngineStop.EngineTooOld)
        EpisodeHandover.SeasonComplete -> Handover.NoNext(EngineStop.SeasonComplete)
    }
    val answer = access(TitleSnapshot(outcome, observed.pace, observed.gate))
    return answer.takeIf { current() === observed }
}
