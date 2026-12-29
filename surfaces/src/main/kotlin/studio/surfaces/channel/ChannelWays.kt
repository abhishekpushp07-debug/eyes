package studio.surfaces.channel

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.Watch
import studio.script.model.ir.ContactTarget
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack

/** One way to say it. [last] is the last line of its row: the app it travels in, or that it does not travel at all. */
internal data class ChannelWay(
    val target: Target,
    val last: String,
)

/**
 * The writer's order, and nothing that sets one way above another. A way without a face is no row. A conversation whose
 * app is not on this phone keeps its row without the app: the card could not show the ways instead.
 */
internal fun Watch.Channel.rows(
    title: TitlePack,
    inPerson: String,
): PersistentList<ChannelWay> =
    ways
        .mapNotNull { way ->
            when (way) {
                is Target.Thread -> title.appOf(way)?.let { ChannelWay(way, it) }
                is ContactTarget -> ChannelWay(way, inPerson).takeIf { title.cast.contacts.any { it.id == way.id } }
                else -> null
            }
        }.toPersistentList()

private fun TitlePack.appOf(way: Target.Thread): String? {
    val host = cast.threads.firstOrNull { it.id == way.id }?.host ?: return null
    return manifest.apps
        .firstOrNull { it.id == host }
        ?.label
        .orEmpty()
}
