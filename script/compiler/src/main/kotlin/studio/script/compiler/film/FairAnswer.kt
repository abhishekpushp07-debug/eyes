package studio.script.compiler.film

import studio.kernel.ProblemCode
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Moment
import studio.script.model.ir.OptionDef
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmTable
import studio.script.model.story.WallSpec
import studio.script.model.story.WallTable
import studio.script.model.story.gap

private const val FIRST = 0
private const val HALVES = 2
private const val MINUTE_MS = 60_000L

/** What makes an answer a matter of luck or of a good phone, and what the writer can do about it. */
internal enum class Unfair(
    private val fault: String,
    private val remedy: String,
) {
    BIND_ANSWER_OUTSIDE("it lies outside what the question shows", "Name a time the film or the wall has"),
    BIND_ANSWER_TIGHT("less than half a second beside it counts", "Leave the last number out, or write 0.5 or more"),
    BIND_ANSWER_EDGE("it takes in the first or the last frame, where a film stands by itself", "Move it into the film"),
    BIND_ANSWER_UNSEEN(
        "no still shows it to somebody whose phone cannot play the film",
        "Give the moment a [[film.seen]] with a still of its own, no longer than what counts",
    ),
    BIND_ANSWERS_TOUCH(
        "another option accepts the same, or begins where it ends",
        "Move them apart, or let less count",
    ),
    BIND_STRETCH_SHORT("it is shorter than a second", "Take a longer part, or ask for a moment"),
    BIND_THING_HIDDEN("the film has no such thing in its picture", "Write its path under [[film.things]]"),
    BIND_TRAIL_BROKEN(
        "a step leads to a camera behind no way out",
        "Add that camera to the exit, or leave the step out",
    ),
    BIND_HOLE_NONE("no such hole is there once every clock is right", "Take the minutes of the hole, rounded outwards"),
    BIND_HOLE_SHORT(
        "a hole is shorter than two minutes",
        "Let every camera be dark for longer, or one of them not at all",
    ),
    BIND_HOLE_EARLY(
        "a hole is there while a clock is still wrong",
        "Let the clock be wrong by more than the hole is long, let one camera see something then, " +
            "or let the story tell of the clock before the wall comes",
    ),
    ;

    /** The names of this list are ours; to the rest of the compiler it is a fault of a clip or of a wall. */
    val code: ProblemCode
        get() = if (this < BIND_TRAIL_BROKEN) ProblemCode.BIND_CLIP_INVALID else ProblemCode.BIND_WALL_INVALID

    override fun toString(): String = "$name: $fault. $remedy"
}

/** Whether every option can be found with eyes and patience alone, on the poorest phone. One fault for each target. */
internal class FairAnswer(
    private val films: FilmTable,
    private val walls: WallTable,
) {
    fun of(options: List<OptionDef>): List<Pair<OptionDef, Unfair>> {
        val told = options.flatMap { option -> option.targets.flatMap { it.inside() }.mapNotNull { fault(it, option) } }
        // Where a fault stands already, a second one about the same answer would only be its echo.
        val sound = options.filter { option -> told.none { it.first === option } }
        val touching = sound.filterIndexed { index, option -> sound.drop(index.inc()).any { option.touches(it) } }
        return told + touching.map { it to Unfair.BIND_ANSWERS_TOUCH }
    }

    private fun fault(
        target: Target,
        option: OptionDef,
    ): Pair<OptionDef, Unfair>? =
        when (target) {
            is Moment -> films[target.clip]?.moment(target)
            is Stretch -> films[target.clip]?.stretch(target)
            is RegionAt -> films[target.clip]?.thing(target)
            is SpanTarget -> target.lane?.let(walls::get)?.hole(target, option.result == ChoiceResult.RIGHT)
            is Target.Sequence -> trail(target)
            else -> null
        }?.let { option to it }

    private fun WallSpec.hole(
        gap: SpanTarget,
        right: Boolean,
    ): Unfair? {
        val end = span.starts + -(-span.lengthMs).floorDiv(MINUTE_MS)
        if (gap.from < span.starts || gap.to > end) return Unfair.BIND_ANSWER_OUTSIDE
        return Unfair.BIND_HOLE_NONE.takeIf { right && holes(films).none { gap(it) == gap } }
    }

    private fun trail(way: Target.Sequence): Unfair? {
        val steps = way.items.filterIsInstance<Target.Hotspot>()
        val wall = steps.firstOrNull()?.let { walls[it.asset.value] } ?: return null
        val lost =
            steps.zipWithNext().any { (from, to) ->
                wall[from.region]?.exits.orEmpty().none { to.region in it.to }
            }
        return Unfair.BIND_TRAIL_BROKEN.takeIf { lost }
    }

    private fun OptionDef.touches(other: OptionDef): Boolean =
        targets.any { own -> other.targets.any { own.touches(it) } }

    private fun Target.touches(other: Target): Boolean {
        if (this is Target.Against) {
            return other is Target.Against && claim == other.claim &&
                target.touches(other.target)
        }
        if (this is RegionAt) return other is RegionAt && films[clip]?.overlap(this, other) == true
        return reach()?.meets(other.reach()) == true
    }
}

/** What an answer accepts: what kind of answer it is and where, and how far each of its ends may lie. */
private class Reach(
    private val where: String,
    private vararg val ends: LongRange,
) {
    fun meets(other: Reach?): Boolean =
        where == other?.where && ends.zip(other.ends).all { (own, its) -> own.adjoins(its) }

    /** One frame between two answers is the least a hand can tell apart from none. */
    private fun LongRange.adjoins(other: LongRange) = first <= other.last.inc() && other.first <= last.inc()
}

private fun Target.reach(): Reach? =
    when (this) {
        is Moment -> Reach("moment $clip", frame.around(within))
        is Stretch -> Reach("stretch $clip", from.around(within), to.around(within))
        // Both ends of a silence rest on something that was seen, so two that overlap are still two answers.
        is SpanTarget, is Target.Sequence -> Reach("$this")
        else -> null
    }

/** A proof can ask for a kept part of a film or a wall. */
internal fun Target.inside(): List<Target> =
    when (this) {
        is Target.Against -> target.inside()
        is SetOf -> items.flatMap { it.inside() }
        else -> listOf(this)
    }

private fun FilmDef.moment(moment: Moment): Unfair? = part(moment.frame, moment.frame, moment.within)

private fun FilmDef.stretch(part: Stretch): Unfair? {
    val place = part(part.from, part.to, part.within)
    val first = place == Unfair.BIND_ANSWER_OUTSIDE || place == Unfair.BIND_ANSWER_TIGHT
    return if (!first && part.to - part.from < size.fps) Unfair.BIND_STRETCH_SHORT else place
}

private fun FilmDef.part(
    from: Int,
    to: Int,
    within: Int,
): Unfair? =
    when {
        to >= size.frames -> Unfair.BIND_ANSWER_OUTSIDE
        within * HALVES < size.fps -> Unfair.BIND_ANSWER_TIGHT
        from - within <= FIRST || to + within >= size.frames.dec() -> Unfair.BIND_ANSWER_EDGE
        listOf(from, to).any { !isSeen(it.around(within)) } -> Unfair.BIND_ANSWER_UNSEEN
        else -> null
    }

private fun FilmDef.thing(target: RegionAt): Unfair? {
    val thing = things.firstOrNull { it.id == target.region }
    val there = (target.frame..target.through).filter { thing?.at(it) != null }
    return when {
        target.through >= size.frames -> Unfair.BIND_ANSWER_OUTSIDE
        there.isEmpty() -> Unfair.BIND_THING_HIDDEN
        !isSeen(there.first().toLong()..there.last()) -> Unfair.BIND_ANSWER_UNSEEN
        else -> null
    }
}

/** Whether a phone that shows stills has a picture of these frames. A still of its own stands for its whole moment. */
private fun FilmDef.isSeen(frames: LongRange): Boolean {
    val strip = stills.strip
    val onStrip = (FIRST until strip.count).any { strip.frameOf(it, size.frames) in frames }
    return onStrip || words.seen.any { it.still != null && it.from in frames && it.to in frames }
}

/** Two things at one place at one time: a finger on one is a finger on the other. */
private fun FilmDef.overlap(
    one: RegionAt,
    two: RegionAt,
): Boolean {
    if (one.clip != two.clip) return false
    val (a, b) = listOf(one, two).map { target -> things.firstOrNull { it.id == target.region } ?: return false }
    val both = maxOf(one.frame, two.frame)..minOf(one.through, two.through)
    return both.any { frame -> a.at(frame)?.box()?.meets(b.at(frame)?.box()) == true }
}

private fun Int.around(within: Int): LongRange = (this.toLong() - within)..(this.toLong() + within)
