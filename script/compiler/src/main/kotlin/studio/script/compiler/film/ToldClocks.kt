package studio.script.compiler.film

import studio.kernel.Outcome
import studio.kernel.ProblemCode.BIND_ANCHOR_AMBIGUOUS
import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.Reach
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.ScriptLines
import studio.script.model.story.StoryLine

/** When the story says that the clock of a camera is wrong. */
internal sealed interface ToldClock {
    /** On every road before the wall comes, or in the words that bring it. */
    data object Before : ToldClock

    /** At this operation, after the wall or on some roads only. */
    data class At(
        val pc: Int,
    ) : ToldClock
}

/** Finds the line that tells of a wrong clock in the episode of the wall and in every one before it. */
internal class ToldClocks(
    private val input: SeasonInput,
    private val arrival: FilmArrival,
) {
    /** [wall] is the operation that brings the wall, below zero for one that he has from before. */
    fun find(
        words: String,
        ref: SourceRef,
        episode: LoweredEpisode,
        wall: Int,
    ): Outcome<ToldClock> {
        val own = episode.pack.header.episode
        val tries = input.episodes.filter { it.pack.header.episode <= own }.associateWith { line(it, words, ref) }
        val twice = tries.values.firstOrNull { all -> all.problemsOrEmpty().any { it.code == BIND_ANCHOR_AMBIGUOUS } }
        val hits = tries.values.mapNotNull { it.getOrNull() }
        val hit = hits.firstOrNull()
        if (twice != null || hit == null) return Outcome.Err((twice ?: tries.getValue(episode)).problemsOrEmpty())
        if (hits.size > ONE) {
            return no(ref, "${hits.joinToString(" and ") { "Episode ${it.episode}" }} have this line. Copy more of it")
        }
        val here = hit.episode == own
        val reach = arrival.reach(hit, episode, wall)
        return when {
            (here && hit.pc == wall) || reach == Reach.Yes -> Outcome.Ok(ToldClock.Before)
            here -> Outcome.Ok(ToldClock.At(hit.pc))
            else -> no(ref, "${unread(hit, reach)}. $AGAIN")
        }
    }

    private fun unread(
        line: StoryLine,
        reach: Reach,
    ) = if (reach == Reach.Unknown) {
        "Too many roads to tell whether everybody has read this line"
    } else {
        "Not everybody has read this line of episode ${line.episode}"
    }

    private fun line(
        episode: LoweredEpisode,
        words: String,
        ref: SourceRef,
    ): Outcome<StoryLine> {
        val written = input.tree.episodes.first { it.number == episode.pack.header.episode }
        val anchors = Anchors(input.tree, written)
        return ScriptLines(anchors, BindingFile.none, episode.pack.ops, episode.sources.refs).line(words, ref)
    }

    private fun no(
        ref: SourceRef,
        message: String,
    ) = Outcome.Err(listOf(invalid(ref, message)))

    private companion object {
        const val ONE = 1
        const val AGAIN = "Tell of the clock on every way, or again here"
    }
}
