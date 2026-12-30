package studio.sim.walk

import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.Rng
import studio.sim.LiveSession
import studio.sim.Move
import studio.sim.MoveKind
import studio.sim.Policy
import studio.sim.Stop
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** How a person reads and how long he thinks. Starting values: they wait for the first players that somebody watches. */
@Suppress("MagicNumber") // The table itself.
public enum class Reader(
    internal val wordsPerMinute: Int,
    internal val thinks: Double,
) {
    QUICK(300, 0.6),
    USUAL(200, 1.0),
    SLOW(120, 1.8),
}

/** What came to the screen: when it began, when it stood there whole, its words, and how long it sounds. */
internal data class Shown(
    val from: Long,
    val at: Long,
    val words: Int,
    val soundMs: Long = 0,
)

/** From one answer to the next: what was shown, when the story began to wait, and what it waited for. */
internal data class Stretch(
    val shown: List<Shown>,
    val waitsAt: Long,
    val asked: Asked? = null,
) {
    /** He reads one thing after the other. A thing that builds itself up is read while it does. */
    fun rest(reader: Reader): Rest {
        val finished =
            shown.fold(NOTHING) { free, row ->
                max(max(free, row.from.toDouble()) + reader.reads(row.words) + row.soundMs, row.at.toDouble())
            }
        val late = max(finished - waitsAt, NOTHING)
        if (asked == null) return Rest(late, NOTHING)
        return Rest(late + reader.reads(asked.words), asked.thinkMs * reader.thinks).within(asked.limitMs)
    }
}

private fun Reader.reads(words: Int): Double = words * MINUTE / wordsPerMinute

/** [thinkMs] is for the usual reader. In a question that runs out [limitMs] is the last moment at which an answer counts. */
internal data class Asked(
    val words: Int,
    val thinkMs: Long,
    val limitMs: Long? = null,
)

/** What a reader adds after the story has begun to wait, in milliseconds. */
internal data class Rest(
    val read: Double,
    val thought: Double,
) {
    /** Whoever is stopped by the clock was stopped while he thought. */
    fun within(limitMs: Long?): Rest {
        if (limitMs == null) return this
        val reading = min(read, limitMs.toDouble())
        return Rest(reading, min(thought, limitMs - reading))
    }
}

/**
 * Minutes. [told] is the director's, and no reader makes it shorter. He reads meanwhile, so [read] is only what keeps the
 * story waiting afterwards.
 */
public data class Minutes(
    val told: Double,
    val read: Double,
    val thought: Double,
) {
    public val all: Double get() = told + read + thought
}

/** How long one road of an episode takes a person. */
public class PlayingTime internal constructor(
    public val episode: Int,
    internal val stretches: List<Stretch>,
) {
    public fun of(reader: Reader): Minutes {
        val rests = stretches.map { it.rest(reader) }
        return Minutes(
            stretches.sumOf { it.waitsAt } / MINUTE,
            rests.sumOf { it.read } / MINUTE,
            rests.sumOf { it.thought } / MINUTE,
        )
    }

    /** One line for the writer, with the [range] of minutes he wants for the usual reader. */
    public fun report(range: IntRange? = null): String {
        val (quick, usual, slow) = Reader.entries.map { of(it).all.roundToInt() }
        val line = "Episode $episode: $usual minutes, $quick for a quick reader and $slow for a slow one."
        return when {
            range == null || usual in range -> line
            usual < range.first -> "$line ${range.first - usual} too short for $range."
            else -> "$line ${usual - range.last} too long for $range."
        }
    }

    public companion object {
        /**
         * Plays [plan] on a [session] that has not begun yet and stands on the same carry, with a clock that only [advance]
         * moves. The answers come at once: what a person adds is worked out afterwards, for each kind of reader.
         */
        public fun of(
            plan: WalkPlan,
            session: TitleSession,
            advance: (Long) -> Unit,
        ): PlayingTime {
            val watch = Watch(plan, session)
            val opening = Vm.run(plan.pack, World.start(plan.title, plan.pack, plan.before))
            val player = LiveSession(session, plan.title, plan.pack, watch.around(advance), opening, watch::answered)
            val road = Policy<Input> { _, given, _ -> Move(plan.beats[given.size].input, MoveKind.SEND) }
            val run = player.run(road, Rng(SEED), known = true)
            check(
                run.stop == Stop.ENDED,
            ) {
                "${plan.title.manifest.id}, episode ${plan.pack.header.episode}, stops on the screen's side: ${run.stop}"
            }
            return PlayingTime(plan.pack.header.episode, watch.stretches())
        }
    }
}

private const val MINUTE = 60_000.0
private const val NOTHING = 0.0

/** The robot's own small detours to other chats. Always the same ones. */
private const val SEED = 1L
