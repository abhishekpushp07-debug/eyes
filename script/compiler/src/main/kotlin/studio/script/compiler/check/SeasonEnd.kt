package studio.script.compiler.check

import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack

/** What he takes with him out of a season, as far as it was asked for. */
public data class SeasonEnd(
    val flags: Set<FlagId>,
    val pins: Set<PinId>,
)

/**
 * Every way in which [flags] and [pins] can stand when a [season] is over, as the walk over all its roads finds them. The
 * robot plays the same season and says whether the walk has missed one. Null when there are too many roads to be sure.
 */
public fun seasonEnds(
    season: List<EpisodePack>,
    flags: Collection<FlagId>,
    pins: Collection<PinId>,
    player: ContactId,
): Set<SeasonEnd>? =
    Roads
        .of(season, flags.map(Fact::Flagged) + pins.map(Fact::Held), player)
        .getOrNull()
        ?.end
        ?.mapTo(mutableSetOf()) { road -> SeasonEnd(road.flags(), road.pins()) }

private fun Road.pins() = facts.filterIsInstance<Fact.Held>().map { it.pin }.toSet()
