// Test compilation only. The production engine provides all four types.
package studio.engine.world

import studio.kernel.FlagId
import studio.kernel.SeasonId
import studio.kernel.TitleId

internal data class EpisodeKey(val title: TitleId, val season: SeasonId, val episode: Int)
internal data class Carry(val flag: FlagId, val meter: Int)
internal data class EpisodeResult(val carry: Carry, val playSeconds: Long, val journalHash: Long)
internal data class World(val episode: EpisodeKey, val carried: Carry, val facts: SeasonFacts)
