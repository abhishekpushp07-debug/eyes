package studio.app.walk

import studio.app.TestPacks
import studio.engine.save.SaveFile
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonState
import studio.engine.world.Stats
import studio.kernel.TitleId
import studio.kernel.getOrNull
import studio.script.model.pack.EpisodePack
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.sim.walk.Road
import studio.sim.walk.WalkPlan
import studio.sim.walk.WalkRoads
import studio.testkit.Fixtures

/** A compiled title, as `compileTitles` leaves it, and the plans for its evenings. */
internal class WalkTitle(
    private val id: TitleId,
) {
    val pack: TitlePack = TestPacks(listOf(id)).installed(id)

    private val episodes: List<EpisodePack> by lazy {
        pack.manifest.seasons
            .first()
            .episodes
            .map { episode(it.number) }
    }

    /** The whole season on [road], each episode from what the one before has left. */
    fun season(road: Road = Road.Best): List<WalkPlan> {
        val first = WalkPlan.of(pack, episodes.first(), road)
        return episodes.drop(ONE).runningFold(first) { plan, next -> plan.next(next) }
    }

    /** One evening on [road], after the best evenings before it. */
    fun evening(
        number: Int,
        road: Road = Road.Best,
    ): WalkPlan {
        val best = season().first { it.pack.header.episode == number }
        return if (road == Road.Best) best else WalkPlan.of(pack, best.pack, road, best.before)
    }

    /** The fewest roads that take everything an evening has. */
    fun cover(number: Int): List<Road> = evening(number).let { WalkRoads.of(pack, it.pack, it.before).roads }

    /** What the disc of a player holds who has not yet begun this evening. */
    fun savedBefore(plan: WalkPlan): SaveFile {
        val evenings =
            plan.pack.header.episode
                .dec()
        val past = EpisodeResult(plan.before, Stats())
        val season = List(evenings) { past }.fold(SeasonState()) { state, result -> state.record(result) }
        return SaveFile(id, pack.manifest.version, season)
    }

    private fun episode(number: Int): EpisodePack {
        val path = "build/titles/${id.value}/s1/e${number.toString().padStart(DIGITS, '0')}.pack"
        return checkNotNull(PackCodec.V1.decode(Fixtures.bytes(path)).getOrNull())
    }

    private companion object {
        const val ONE = 1
        const val DIGITS = 2
    }
}
