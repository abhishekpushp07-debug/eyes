package studio.engine.world

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import studio.kernel.PinId

/** Results expose persistent snapshots. The episode's timeline is deliberately absent. */
public val Carry.pins: PersistentMap<PinId, PinState> get() = inventory.pins
public val Carry.playerPins: PersistentSet<PlayerPin> get() = inventory.playerPins

public val EpisodeResult.inputs: Int get() = stats.inputs
public val EpisodeResult.wrongAttempts: Int get() = stats.wrong
public val EpisodeResult.hints: Int get() = stats.hints
