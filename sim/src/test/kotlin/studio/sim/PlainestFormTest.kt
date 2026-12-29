package studio.sim

import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A phone that cannot turn a room shows its stills. The robot plays with nothing else in its hands. */
@Suppress("MagicNumber") // Questions counted from nought.
internal class PlainestFormTest {
    private val title = PlaceTitle.title
    private val pack = PlaceTitle.bound
    private val shown =
        PlaceTitle.place.stands.flatMapTo(mutableSetOf()) { stand ->
            stand.pictures
                ?.still
                ?.regions
                .orEmpty()
                .map { it.id } + stand.id
        }

    private fun Target.names(): List<String> =
        when (this) {
            is Target.Hotspot -> listOf(region)
            is Target.Sequence -> items.flatMap { it.names() }
            else -> emptyList()
        }

    /** The same questions, where a finger finds only [names]. */
    private fun with(names: Set<String>): EpisodePack {
        fun OptionDef.shown(): OptionDef {
            val found = targets.filter { names.containsAll(it.names()) }
            return OptionDef(label, say, result, pins, found, flags, meters, outcome, glyph)
        }
        val questions =
            pack.interactions.map {
                InteractionDef(it.present, it.tool, it.resolve, it.prompt, it.anchor, it.options.map { o -> o.shown() })
            }
        return with(pack) { EpisodePack(header, ops, questions, pages, pins, places, assets, direction) }
    }

    private fun firstRight(episode: EpisodePack) =
        VmRun(episode, title.manifest.vocab).play(World.start(title, episode), FirstRight(), Rng(1))

    @Test
    fun thePicturesAloneGiveEveryAnswerOnEveryRoad() {
        val plain = with(shown)
        assertEquals(pack.interactions.map { it.options }, plain.interactions.map { it.options })
        val roads = MiniRoutes(title, plain)
        roads.explore(Carry())
        assertEquals(setOf(Stop.ENDED), roads.stops)
        assertTrue(roads.report().full)
        assertEquals(emptyList(), firstRight(plain).chosen(), "nobody needs the written list")
    }

    @Test
    fun withoutOneRegionOnlyTheWrittenListIsLeft() {
        val poorer = with(shown - "square")
        assertEquals(
            emptyList(),
            poorer.interactions
                .first()
                .options
                .first()
                .targets,
        )
        val road = firstRight(poorer)
        assertEquals(listOf(0), road.chosen(), "one tap less in the pictures, one line more to read")
        assertEquals(Stop.ENDED, road.stop)
    }

    private fun RunTrace<World, Input>.chosen(): List<Int> =
        journal.filterIsInstance<Input.Choose>().map { it.interaction }
}
