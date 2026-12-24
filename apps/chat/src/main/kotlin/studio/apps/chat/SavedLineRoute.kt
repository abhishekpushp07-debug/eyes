package studio.apps.chat

import studio.engine.world.EpisodeKey
import studio.engine.world.PlayerPin
import studio.engine.world.World

/** The owner is the episode at save time, never inferred from the current inventory. */
internal data class SavedLine(
    val origin: EpisodeKey,
    val pin: PlayerPin,
)

/** A carried positive sequence identifies a row only in its original episode.
 * Archive rows are stable within a loaded title. A missing row must never highlight its neighbour.
 */
internal fun ChatLinks.savedLine(
    line: SavedLine,
    current: World,
): ChatDestination? {
    val (origin, pin) = line
    if (pin.episode != origin.episode) return null
    if (origin.title != current.episode.title || pin !in current.inventory.playerPins) return null
    if (pin.seq >= FIRST_LIVE && origin != current.episode) return null
    val items = current.threads[pin.thread]?.items ?: return null
    if (items.binarySearchBy(pin.seq) { it.seq } < FIRST_LIVE) return null
    val seq = pin.seq.toLong()
    return route(pin.thread, seq)?.takeIf { it.route.at == seq }
}

private const val FIRST_LIVE = 0
