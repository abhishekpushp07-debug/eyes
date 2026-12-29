package studio.sim

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.MeterId
import studio.kernel.SourceRef
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Moment
import studio.script.model.ir.OptionDef
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The fixture of Phase 69: Episode 1 as it was once written and after its second look, and Episode 2 that asks about its film. */
@Suppress("MagicNumber") // Questions and options, counted from nought, and seasons.
internal class CartStoryTest {
    private val before = read("before")
    private val after = read("after")
    private val old = before.episodes.first()
    private val new = after.episodes.first()
    private val trust = checkNotNull(MeterId.of("trust").getOrNull())

    private fun read(version: String): CompiledInputs {
        val folder = Fixtures.repoRoot().resolve("script/compiler/build/fixtures/cart/$version/p69")
        val read = CompiledInputs.read(folder)
        return checkNotNull(read.getOrNull()) { read.problemsOrEmpty().joinToString() }
    }

    private fun CompiledInputs.sourced(): List<LoweredEpisode> =
        episodes.map { pack -> LoweredEpisode(pack, OpSourceMap(pack.ops.indices.map { SourceRef("cart", it.inc()) })) }

    /** Gives these options in their turn, each by the answer that [by] takes from it. */
    private fun play(
        pack: EpisodePack,
        options: List<Int>,
        by: (OptionDef) -> Target,
    ): World =
        options.foldIndexed(Vm.run(pack, World.start(after.title, pack)).world) { question, world, option ->
            val answer = by(pack.interactions[question].options[option])
            checkNotNull(Vm.apply(pack, world, Input.Submit(question, answer)).getOrNull()).world
        }

    @Test
    fun bothVersionsEndOnEveryRoad() {
        for (version in listOf(before, after)) {
            var carries = setOf(Carry())
            for (episode in version.episodes) {
                val roads = MiniRoutes(version.title, episode)
                for (found in carries.map(roads::explore)) assertEquals(0 to 0, found.stuck to found.faults)
                assertEquals(setOf(Stop.ENDED), roads.stops)
                assertTrue(roads.report().full)
                carries = roads.carries.toSet()
            }
            assertTrue(carries.size > 1)
        }
    }

    @Test
    fun theSecondLookTellsTheSameStory() {
        assertEquals(emptyList(), sameStory(old, new))
        assertEquals(0, walksApart(after.title, old, new, walks = 200))
        assertEquals(0, savesApart(after.title, old, new, walks = 200))
    }

    /** The newest answer of an option stands first, the one that old saves hold stands last. */
    @Test
    fun theFilmAndTheRoomGiveTheSameWorldAsTheLogAndThePhoto() {
        for (time in 0..2) {
            for (spot in 0..2) {
                val read = play(old, listOf(time, spot)) { it.targets.single() }
                val seen = play(new, listOf(time, spot)) { it.targets.first() }
                assertEquals(WorldHash.of(read), WorldHash.of(seen), "options $time and $spot")
            }
        }
        val (time, spot) = new.interactions.map { asked -> asked.options.first().targets }
        assertIs<Moment>(time.first())
        assertIs<Target.Message>(time.last())
        assertEquals("storeroom", assertIs<Target.Hotspot>(spot.first()).asset.value)
        assertIs<RegionAt>(
            after.episodes
                .last()
                .interactions
                .last()
                .options
                .first()
                .targets
                .first(),
        )
    }

    @Test
    fun theWrongTimeCostsTrustAndTakesTheOtherRoad() {
        val worlds = (0..2).map { time -> play(new, listOf(time)) { it.targets.first() } }
        assertEquals(listOf(1, -1, -1), worlds.map { it.meters[trust] })
        assertNotEquals(worlds[0].flags, worlds[1].flags)
        assertEquals(worlds[1].flags, worlds[2].flags)
    }

    @Test
    fun nobodyIsAskedAboutWhatHeWasNeverShown() {
        val season = after.sourced()
        assertEquals(emptyList(), FairMedia(after.title, season).unfair(200, 1))
        val alone = FairMedia(after.title, season.takeLast(1)).unfair(20, 1).map { it.substringBefore(',') }
        assertEquals(setOf("s1.e2:7 asks about place storeroom", "s1.e2:11 asks about film gate"), alone.toSet())
    }

    @Test
    fun tenThousandSeasonsLeaveNothingUnseen() {
        assertEquals(emptyList(), SimStudio(Fixtures.repoRoot()).through(SimRequest("p69", 10_000, 1, null)))
        val season = after.sourced()
        assertEquals(emptyList(), Playtest(after.title, season, emptyList()).run(10_000, 1).unfinished(season))
    }
}
