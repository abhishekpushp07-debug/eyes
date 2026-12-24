package studio.engine.world

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import studio.kernel.PinId

/** Results expose persistent snapshots. The episode's timeline is deliberately absent. */
internal val Carry.pins: PersistentMap<PinId, PinState> get() = inventory.pins
internal val Carry.playerPins: PersistentSet<PlayerPin> get() = inventory.playerPins

internal val EpisodeResult.inputs: Int get() = stats.inputs
internal val EpisodeResult.wrongAttempts: Int get() = stats.wrong
internal val EpisodeResult.hints: Int get() = stats.hints
