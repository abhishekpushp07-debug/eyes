package studio.engine.session

import studio.engine.world.EpisodeKey

/** Read-only availability at one session revision. Recheck availability before starting. */
public sealed interface EpisodeHandover {
    @ConsistentCopyVisibility
    public data class Available internal constructor(public val key: EpisodeKey) : EpisodeHandover

    @ConsistentCopyVisibility
    public data class PackMissing internal constructor(public val key: EpisodeKey) : EpisodeHandover

    public data object SeasonComplete : EpisodeHandover
    public data object EngineTooOld : EpisodeHandover
}

/** Under the session writer, bind the lookup and any missing target to one validated between-episode checkpoint. */
internal fun SeasonFlow.handover(): EpisodeHandover {
    val observed = checkpoint
    check(observed.between)
    val result = next()
    check(checkpoint === observed)
    return when (result) {
        is Next.Episode -> EpisodeHandover.Available(result.key)
        is Next.None -> when (result.reason) {
            NoNextReason.SeasonComplete -> EpisodeHandover.SeasonComplete
            NoNextReason.EngineTooOld -> EpisodeHandover.EngineTooOld
            NoNextReason.PackMissing -> {
                val last = observed.results.last().key
                EpisodeHandover.PackMissing(last.copy(episode = Math.incrementExact(last.episode)))
            }
        }
    }
}
