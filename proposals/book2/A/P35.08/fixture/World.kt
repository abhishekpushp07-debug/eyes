// Test compilation only. This extends the P35.07 fixture with P10.16 replay and held pins.
package studio.engine.world

import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.TitleId

internal data class EpisodeKey(val title: TitleId, val season: SeasonId, val episode: Int)
internal data class PinState(val grantedSeq: Int)
internal data class Inventory(val pins: Map<PinId, PinState>)
internal data class Carry(val flag: FlagId, val meter: Int, val inventory: Inventory)
internal class Replay(val seed: Long, codes: List<Int>) {
    val codes: List<Int> = buildList { addAll(codes) }
}
internal data class EpisodeResult(val carry: Carry, val playSeconds: Long, val journalHash: Long, val replay: Replay)
internal data class World(val episode: EpisodeKey, val carried: Carry, val facts: SeasonFacts)
