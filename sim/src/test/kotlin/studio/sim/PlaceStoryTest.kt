package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.place.Places
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.MeterId
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Target

/** Three questions in one room: a touch, a stand and a length. After the last one only the player's own line is left. */
@Suppress("MagicNumber") // Questions and options, counted from nought.
internal class PlaceStoryTest {
    private val title = PlaceTitle.title
    private val pack = PlaceTitle.bound
    private val trust = checkNotNull(MeterId.of("trust").getOrNull())

    private fun answer(
        ask: Places.Ask,
        vararg names: String,
    ): Target = checkNotNull(Places.answer(PlaceTitle.place, ask, names.toList())) { names.joinToString() }

    private fun touch(name: String) = answer(Places.Ask.TOUCH, name)

    private fun stand(name: String) = answer(Places.Ask.STAND, name)

    private fun length(
        from: String,
        to: String,
    ) = answer(Places.Ask.TAPE, from, to)

    /** Gives each target to the question that is open when its turn comes. */
    private fun play(vararg given: Target): Step =
        given.fold(Vm.run(pack, World.start(title, pack))) { step, target ->
            val question = (step.block as Block.NeedsChoice).interaction
            checkNotNull(Vm.apply(pack, step.world, Input.Submit(question, target)).getOrNull())
        }

    private fun Step.open(): Int? = (block as? Block.NeedsChoice)?.interaction

    private fun Step.trust(): Int = world.meters[trust] ?: 0

    @Test
    fun everyRoadEndsWithAndWithoutTheRoom() {
        for (episode in listOf(pack, PlaceTitle.plain)) {
            val roads = MiniRoutes(title, episode)
            val found = roads.explore(Carry())
            assertEquals(setOf(Stop.ENDED), roads.stops)
            assertEquals(0 to 0, found.stuck to found.faults)
            assertTrue(roads.report().full)
        }
    }

    @Test
    fun theRobotGivesEveryAnswerRightAndWrong() {
        fun run(
            episode: EpisodePack,
            policy: Policy<Input>,
        ) = VmRun(episode).play(World.start(title, episode), policy, Rng(1))
        val every =
            pack.interactions
                .flatMapIndexed {
                    i,
                    asked,
                    ->
                    asked.options.indices.map { OptionKey(i, it) }
                }.toSet()
        val right = run(pack, FirstRight())
        assertEquals(Stop.ENDED, right.stop)
        assertEquals(setOf(OptionKey(0, 0), OptionKey(1, 0), OptionKey(2, 0)), right.picks.keys)
        val wrong = run(pack, WrongFirst())
        assertEquals(Stop.ENDED, wrong.stop)
        assertEquals(every - OptionKey(1, 0), wrong.picks.keys)
    }

    @Test
    fun oneWrongAnswerCostsSomethingAndTheRoadGoesOn() {
        val seen = play(touch("square"), stand("c"))
        val missed = play(touch("square"), stand("a"))
        assertEquals(1 to -1, seen.trust() to missed.trust())
        assertEquals(seen.open(), missed.open())
        val rest = arrayOf(touch("square"), stand("a"), length("hatch-a", "hatch-b"))
        assertEquals(Block.NeedsSend, play(*rest).block)
    }

    @Test
    fun whoMeasuresTheCrateFirstLosesNothingAndIsAskedForTheOtherHalf() {
        val begun = arrayOf(touch("square"), stand("c"))
        val before = play(*begun)
        val crate = play(*begun, length("crate-b", "crate-a"))
        assertEquals(before.trust(), crate.trust())
        assertEquals(before.open(), crate.open())
        assertEquals(before.world.flags, crate.world.flags)
        val again = Input.Submit(2, length("crate-a", "crate-b"))
        assertNull("the same answer once more is refused, not counted", Vm.apply(pack, crate.world, again).getOrNull())
        assertEquals(Block.NeedsSend, play(*begun, length("crate-b", "crate-a"), length("hatch-b", "hatch-c")).block)
    }

    @Test
    fun aLengthIsTheSameFromBothEnds() {
        val begun = arrayOf(touch("square"), stand("c"))
        val there = play(*begun, length("hatch-a", "hatch-b"))
        val back = play(*begun, length("hatch-b", "hatch-a"))
        assertEquals(Block.NeedsSend, there.block)
        assertEquals(WorldHash.of(there.world), WorldHash.of(back.world))
        val across = play(*begun, length("crate-a", "hatch-a"))
        assertEquals(2, across.open())
        assertEquals(
            1,
            across.world.pending
                .attempt(2)
                .misses,
        )
    }

    @Test
    fun theFactsOfTheRoomCarryTheStory() {
        val room = PlaceTitle.place

        fun read(
            from: String,
            to: String,
        ) = checkNotNull(Places.reading(room, from, to)).centimetres
        val hatch = listOf(read("hatch-a", "hatch-b"), read("hatch-b", "hatch-c"))
        val crate = listOf(read("crate-a", "crate-b"), read("crate-b", "crate-c"))
        assertTrue(crate.min() > hatch.max())
        assertEquals(crate.sorted(), listOf(read("square-a", "square-b"), read("square-b", "square-c")).sorted())
        assertEquals(emptyList<String>(), room.faults())
    }
}
