@file:UseSerializers(SavedPinId::class, SavedThreadId::class)

package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import studio.engine.save.SavedList
import studio.engine.save.SavedMap
import studio.engine.save.SavedPinId
import studio.engine.save.SavedSet
import studio.engine.save.SavedThreadId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Target

@Serializable
internal data class PinUse(
    val interaction: Int,
    @get:JvmSynthetic internal val result: ChoiceResult,
    val episode: Int,
) {
    override fun toString(): String = "PinUse(interaction=$interaction, episode=$episode)"
}

@Serializable
@OptIn(ExperimentalSerializationApi::class, ExperimentalVersionOverloading::class)
public data class PlayerPin(
    val thread: ThreadId,
    val seq: Int,
    val episode: Int,
    /** One frame, one phrase or one detail of what stands in the row. Null means the whole row, and that is another pin. */
    @IntroducedAt("1.1")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    val part: Target? = null,
)

@Serializable
@ConsistentCopyVisibility
public data class PinState internal constructor(
    val grantedSeq: Int,
    val source: String? = null,
    @Serializable(with = SavedList::class)
    internal val usedIn: PersistentList<PinUse> = persistentListOf(),
)

@Serializable
public data class Inventory(
    @Serializable(with = SavedMap::class)
    val pins: PersistentMap<PinId, PinState> = persistentMapOf(),
    @Serializable(with = SavedSet::class)
    val playerPins: PersistentSet<PlayerPin> = persistentSetOf(),
) {
    public operator fun contains(pin: PinId): Boolean = pin in pins
}

internal fun Inventory.grant(
    pin: PinId,
    seq: Int,
    source: String? = null,
): Inventory {
    if (pin in pins) return this
    return Inventory(pins.putting(pin, PinState(seq, source)), playerPins)
}

internal fun Inventory.use(
    pin: PinId,
    interaction: Int,
    result: ChoiceResult,
    episode: Int,
): Inventory {
    val state = pins[pin] ?: return this
    val history = state.usedIn.adding(PinUse(interaction, result, episode))
    return Inventory(pins.putting(pin, PinState(state.grantedSeq, state.source, history)), playerPins)
}

/** Only player bookmarks have a removal operation. A request for a story id is a no-op. */
@Suppress("UNUSED_PARAMETER")
internal fun Inventory.remove(pin: PinId): Inventory = this

internal fun Inventory.save(pin: PlayerPin): Inventory {
    if (pin in playerPins || playerPins.count { it.episode == pin.episode } >= PLAYER_PIN_LIMIT) return this
    return Inventory(pins, playerPins.adding(pin))
}

internal fun Inventory.drop(pin: PlayerPin): Inventory =
    if (pin !in playerPins) this else Inventory(pins, playerPins.removing(pin))

internal const val PLAYER_PIN_LIMIT = 60
