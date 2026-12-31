package studio.sim

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.compiler.check.SeasonEnd
import studio.script.compiler.check.seasonEnds
import studio.script.model.ir.EpisodePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * "No road leads there" is said to the writer by a walk that knows the engine only from hearsay. Here the engine is the
 * judge: every small season is played in every way there is, question by question and clue by clue, until nothing new comes.
 */
internal class RoadsAndEngineTest {
    private val armed = checkNotNull(played(SmallSeasons.before, Carry())).single()

    /** Where he only chooses, both know the same ends, however late he is and however often a clue lies there. */
    @Test
    fun withoutProofsTheWalkAndTheEngineKnowTheSameEnds() {
        for (again in listOf(false, true)) {
            val told = compare(SmallSeasons.Kind(again, proofs = false))
            assertEquals(emptyList(), told.missed, "The engine gets there and the walk says that nobody does")
            assertEquals(emptyList(), told.invented, "The walk says that he can get there and nobody does")
        }
    }

    /** With proofs the walk may promise too much, for it lets him set one aside. It never says "nobody" where he gets. */
    @Test
    fun withProofsNoEndOfTheEngineIsUnknownToTheWalk() {
        for (again in listOf(false, true)) {
            val told = compare(SmallSeasons.Kind(again, proofs = true))
            assertEquals(emptyList(), told.missed, "The engine gets there and the walk says that nobody does")
        }
    }

    private class Told(
        val missed: List<String>,
        val invented: List<String>,
    )

    private fun compare(kind: SmallSeasons.Kind): Told {
        val (missed, invented) = List(PAIR) { mutableListOf<String>() }
        var whole = NONE
        var several = NONE
        for (seed in generateSequence(ONE) { it.inc() }.takeWhile { whole < SEASONS && it < TRIES }) {
            val season = SmallSeasons.draw(Rng(seed.toLong()), kind)
            val truth = ends(season) ?: continue
            val walked = checkNotNull(seasonEnds(season, SmallSeasons.FLAGS, SmallSeasons.PINS, SmallSeasons.player))
            whole++
            if (truth.size > PAIR) several++
            (truth - walked).takeIf { it.isNotEmpty() }?.let { missed += "season $seed: $it" }
            (walked - truth).takeIf { it.isNotEmpty() }?.let { invented += "season $seed: $it" }
        }
        System.out.appendLine(
            "$kind: $whole seasons, $several with more than two ends, ${invented.size} with more in the walk",
        )
        assertEquals(SEASONS, whole, "seasons that were played to all their ends")
        assertTrue(several > SEASONS / PAIR, "Only $several seasons had more than two ends")
        return Told(missed, invented)
    }

    /** All the ends of both evenings. Null when one of them has more roads than a test can wait for. */
    private fun ends(season: List<EpisodePack>): Set<SeasonEnd>? {
        var hands = listOf(armed)
        for (evening in season) {
            val after = hands.map { played(evening, it) ?: return null }.flatten()
            hands = after.distinctBy(::end)
        }
        return hands.mapTo(mutableSetOf(), ::end)
    }

    private fun end(hand: Carry): SeasonEnd =
        SeasonEnd(
            hand.flags.filterTo(mutableSetOf()) { it in SmallSeasons.FLAGS },
            hand.inventory.pins.keys
                .filterTo(mutableSetOf()) { it in SmallSeasons.PINS },
        )

    private fun played(
        evening: EpisodePack,
        hand: Carry,
    ): Set<Carry>? {
        val start = Vm.run(evening, World.start(SmallSeasons.title, evening, hand))
        val seen = mutableSetOf(WorldHash.of(start.world))
        val open = ArrayDeque(listOf(start))
        val done = mutableSetOf<Carry>()
        while (open.isNotEmpty() && seen.size < ROADS) {
            val step = open.removeFirst()
            check(step.world.status != Status.FAULTED) { "The engine cannot play this season" }
            step.world.result?.let { done += it.carry }
            // The clock runs only for the question that the story waits for (SessionClock). What he has set aside has none.
            val late = (step.block as? Block.NeedsChoice)?.let { Input.Timeout(it.interaction) }
            for (input in VmMoves.valid(evening, step, Rng(ONE.toLong())).map { it.input } + listOfNotNull(late)) {
                val next = Vm.apply(evening, step.world, input).getOrNull() ?: continue
                if (seen.add(WorldHash.of(next.world))) open += next
            }
        }
        return done.takeIf { open.isEmpty() }
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val PAIR = 2

        /** Of each of the four kinds. */
        const val SEASONS = 250
        const val TRIES = 1_000
        const val ROADS = 6_000
    }
}
