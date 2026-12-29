package studio.script.compiler.bind

import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.script.compiler.resolve.SeasonTree

/** A place in the season: the beginning of an episode or, with [line], one line of it. */
internal data class SeasonPoint(
    val episode: Int,
    val line: SourceRef? = null,
) : Comparable<SeasonPoint> {
    override fun compareTo(other: SeasonPoint): Int = compareValuesBy(this, other, { it.episode }, { it.line?.line })
}

private val written = Regex("""e(\d+)(?:\s*·\s*(\S.*))?""")

/** `e2` is where the episode begins. `e2 · <anchor>` is a line of it, with the anchors of a binding file. */
internal fun SeasonTree.point(
    raw: String,
    ref: SourceRef,
    unknown: ProblemCode,
): Outcome<SeasonPoint> {
    val parts = written.matchEntire(raw)?.destructured
    val (number, anchor) =
        parts ?: return Outcome.Err(listOf(invalid(ref, "Write a place as e2 or as e2 · <anchor>", unknown)))
    val episode =
        episodes.find { it.number == number.toIntOrNull() && it.ast != null }
            ?: return Outcome.Err(listOf(invalid(ref, "There is no episode e$number", unknown)))
    if (anchor.isEmpty()) return Outcome.Ok(SeasonPoint(episode.number))
    return Anchors(this, episode).at(anchor.trim(), ref).map { SeasonPoint(episode.number, it.ref) }
}
