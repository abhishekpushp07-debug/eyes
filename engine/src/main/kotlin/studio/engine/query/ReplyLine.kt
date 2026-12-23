package studio.engine.query

import studio.engine.world.EpisodeKey
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation

/**
 * Resolve the selected words at the moment of a pick, before applying the input.
 * A null result never authorizes a flight. Only the accepted choice may be animated.
 */
public fun World.replyLine(
    pack: EpisodePack,
    index: Int,
    option: Int,
): String? {
    val header = pack.header
    if (status != Status.RUNNING || episode != EpisodeKey(header.title, header.season, header.episode)) return null
    val view = interactionView(pack, index) ?: return null
    if (view.present != Presentation.REPLY || view.options.none { it.index == option && !it.tried }) return null
    return pack.interactions[index].options[option].say
}
