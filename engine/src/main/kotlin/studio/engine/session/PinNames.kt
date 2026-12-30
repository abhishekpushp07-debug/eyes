package studio.engine.session

import kotlinx.collections.immutable.toPersistentMap
import studio.engine.vm.evidenceId
import studio.engine.world.Inventory
import studio.kernel.Graphemes

private const val LONGEST = 48

/** [text] as the name of a kept line. Null for none at all, for one with a break in it and for one that no card holds. */
public fun pinName(text: String): String? =
    text.trim().takeIf { name ->
        name.isNotEmpty() && name.none(Char::isISOControl) && Graphemes.count(name) <= LONGEST
    }

/** Only a line he holds has a name. */
internal fun SessionState.withPinName(intent: Intent.NamePin): ViewState {
    val name = pinName(intent.name)
    val held =
        view.raw.inventory.playerPins
            .any { it.evidenceId == intent.pin }
    if (name == null || !held) return viewState
    val player = viewState.player
    return viewState.copy(player = player.copy(names = player.names.putting(intent.pin.value, name)))
}

/** A line that is kept once more is another find. It does not inherit the name of the first. */
internal fun ViewState.naming(inventory: Inventory): ViewState {
    if (player.names.isEmpty()) return this
    val held = inventory.playerPins.mapTo(mutableSetOf()) { it.evidenceId.value }
    val names = player.names.filterKeys(held::contains)
    return if (names.size == player.names.size) this else copy(player = player.copy(names = names.toPersistentMap()))
}
