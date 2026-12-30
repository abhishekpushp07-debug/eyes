package studio.sim.walk

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.script.model.story.EndingTable
import studio.sim.ExecutionCounts
import studio.sim.FirstRight
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.OptionKey
import studio.sim.Policy
import studio.sim.Random
import studio.sim.RunTrace
import studio.sim.Stop
import studio.sim.VmRun
import studio.sim.WrongFirst

/** Which answers a player gives. */
public sealed interface Road {
    /** Every answer is right the first time. */
    public data object Best : Road

    /** Every wrong answer once, then the right one. */
    public data object WrongFirst : Road

    /** Answers drawn from [seed]. The same seed is the same road for ever. */
    public data class Seeded(
        val seed: Long,
    ) : Road

    /** These answers first, in this order, as they stand in a journal. After them every answer is right the first time. */
    public data class Given(
        val answers: PersistentList<Input>,
    ) : Road {
        override fun toString(): String = "Given(${answers.size} answers)"
    }

    /** Whatever leads to [goal]. With an even [seed] he answers all else right, with an odd one he draws from it. */
    public data class Toward(
        val goal: Place,
        val seed: Long,
    ) : Road
}

/** How far the story is told and what it made of the world. Two players who stand equal have seen and done the same. */
public data class Stand(
    val told: Int,
    val hash: String,
)

/** One answer, and where it leads. */
public data class Beat(
    val input: Input,
    val after: Stand,
)

/**
 * One episode on one road, played by the engine alone. The walk through the real screens gives the same answers and must
 * stand where this plan stands, after the opening and after each beat.
 */
@Suppress("LongParameterList") // Made in one place, below.
public class WalkPlan internal constructor(
    public val title: TitlePack,
    public val pack: EpisodePack,
    public val road: Road,
    /** What the season had left behind when this episode began. */
    public val before: Carry,
    public val opening: Stand,
    public val beats: List<Beat>,
    /** What the next episode begins with. */
    public val after: Carry,
    internal val picks: Set<OptionKey>,
) {
    /** The next episode on the same road. Another season begins with empty hands. */
    public fun next(episode: EpisodePack): WalkPlan {
        val goesOn = episode.header.season == pack.header.season
        return of(title, episode, road, if (goesOn) after else Carry())
    }

    public companion object {
        /** Fails when the road does not reach an end: a plan is a whole episode or none. */
        public fun of(
            title: TitlePack,
            episode: EpisodePack,
            road: Road = Road.Best,
            before: Carry = Carry(),
        ): WalkPlan {
            val stands = mutableListOf<Stand>()
            val run = road.play(title, episode, before) { stands.add(it.stand()) }
            val beats = run.journal.zip(stands.drop(OPENING), ::Beat).toPersistentList()
            val after = checkNotNull(run.world.result).carry
            return WalkPlan(title, episode, road, before, stands.first(), beats, after, run.picks.keys)
        }

        private const val OPENING = 1
    }
}

public fun Step.stand(): Stand = Stand(world.seq, WorldHash.of(world))

/** Fails when the road does not reach an end, and says where. */
internal fun Road.play(
    title: TitlePack,
    episode: EpisodePack,
    before: Carry,
    observe: (Step) -> Unit = {},
): RunTrace<World, Input> {
    val play = VmRun(episode, title.manifest.vocab, observe = observe)
    val player = policy(title, episode, before)
    val heard = Policy<Input> { moves, history, rng -> player.choose(moves.filterNot { it.isMiss }, history, rng) }
    val given = (this as? Road.Given)?.answers.orEmpty()
    val start = given.follow(episode, World.start(title, episode, before), observe)
    val run = play.play(start, heard, Rng(seed()))
    check(run.stop == Stop.ENDED) {
        "Episode ${episode.header.episode} on $this stops at input ${run.journal.size}: ${run.stop}"
    }
    if (given.isEmpty()) return run
    val counts = ExecutionCounts(run.ops, run.picks, run.counts)
    return RunTrace(given + run.journal, run.world, counts, run.stop)
}

/** The world after these answers. Whoever goes on from here is the first to speak of it. */
private fun List<Input>.follow(
    episode: EpisodePack,
    start: World,
    observe: (Step) -> Unit,
): World =
    fold(start) { world, answer ->
        val asked = Vm.run(episode, world)
        observe(asked)
        val next = Vm.apply(episode, asked.world, answer).getOrNull()?.world
        requireNotNull(next?.takeIf { it !== asked.world }) { "The engine does not take $answer here" }
    }

private fun Road.policy(
    title: TitlePack,
    episode: EpisodePack,
    before: Carry,
): Policy<Input> =
    when (this) {
        Road.Best, is Road.Given -> FirstRight()
        Road.WrongFirst -> WrongFirst()
        is Road.Seeded -> Random()
        is Road.Toward -> steering(title, episode, before)
    }

internal fun Road.Toward.steering(
    title: TitlePack,
    episode: EpisodePack,
    before: Carry,
): Steering =
    Steering(episode, before, careful = seed % HALF == EVEN, Rng(seed)).toward(goal, EndingTable.TABLE.of(title))

/** A wrong thing that no option names is counted by the tool on the screen. The engine never hears of it. */
private val Move<Input>.isMiss: Boolean get() = kind == MoveKind.TARGET && key == null

private fun Road.seed(): Long =
    when (this) {
        is Road.Seeded -> seed
        is Road.Toward -> seed
        else -> FIXED_SEED
    }

/** Some answers have many right forms, such as a phrase of a message. A road without a seed always takes the same one. */
private const val FIXED_SEED = 1L
private const val HALF = 2L
private const val EVEN = 0L
