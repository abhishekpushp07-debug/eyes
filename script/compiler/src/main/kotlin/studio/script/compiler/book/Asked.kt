package studio.script.compiler.book

import studio.kernel.Fold
import studio.kernel.StoryInstant
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.story.LaneId

/** The tool whose questions are answered on the timeline. */
internal const val TIMELINE_TOOL = "timeline"

/** What an option of a timeline question asks for. */
internal sealed interface Asked {
    /** A stretch in which nothing vouches for [lane], or for one of them all when it is null. */
    data class Silence(
        val lane: LaneId?,
        val from: StoryInstant,
        val to: StoryInstant,
    ) : Asked

    /** Two things that cannot both be true. */
    data class Pair(
        val things: List<Target>,
    ) : Asked
}

/** Whether both name one thing. An option of a question holds the words of a message only as the search folds them. */
internal fun Target.isSame(other: Target): Boolean =
    if (this is Target.Message && other is Target.Message) {
        thread == other.thread && Fold.normalize(fragment) == Fold.normalize(other.fragment)
    } else {
        this == other
    }

/** Null for a target that is not an answer on the timeline. */
internal fun Target.asked(): Asked? =
    when (this) {
        is SpanTarget -> Asked.Silence(lane?.let(::LaneId), from, to)
        is SetOf -> Asked.Pair(items.toList())
        else -> null
    }
