package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.place.Places
import studio.engine.place.kept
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

    /** What each option measures. The room is drawn by a script and the answers are written by hand, so they are compared. */
    @Test
    fun theFactsOfTheRoomCarryTheStory() {
        val room = PlaceTitle.place
        val (sides, corners, crate, window) =
            pack.interactions.last().options.map { option ->
                option.targets.map { checkNotNull(Places.kept(room, it)).centimetres }
            }
        assertTrue("no way through: $crate against $sides", crate.min() > sides.max())
        assertTrue("the long way across is the longest", corners.min() > sides.max())
        assertEquals(listOf(1, 1, 2, 6), listOf(window, corners, sides, crate).map { it.size })
        val dust = listOf(length("square-a", "square-b"), length("square-b", "square-c"))
        val long = checkNotNull(Places.reading(room, "crate-a", "crate-b"))
        assertTrue("the crate fits its square", long.centimetres in dust.map { Places.kept(room, it)?.centimetres })
        assertEquals(emptyList<String>(), room.faults())
    }
}
