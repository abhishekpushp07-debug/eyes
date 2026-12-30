package studio.script.compiler.report

import studio.kernel.AssetId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.FilmTable
import studio.script.model.story.FilmWords

/**
 * The moments of a film that no line of its text leads to. Who cannot see the film goes from line to line and stands
 * where each begins, so one line has to begin inside what is right. Of several ways to give it, one is enough.
 */
internal fun EpisodePack.untold(): List<MediaFault> {
    val films = films()
    return interactions
        .flatMapIndexed { question, asked ->
            val right = asked.options.filter { it.result == ChoiceResult.RIGHT }
            right.flatMap { option ->
                val ways = option.targets.map { way -> way.moments().filterNot { it.isTold(films) } }
                ways.minByOrNull { it.size }.orEmpty().map { it.untold(question.inc()) }
            }
        }.distinct()
}

private class FilmMoment(
    private val film: AssetId,
    private val frames: IntRange,
    private val isEnd: Boolean = false,
) {
    /** A film without any words has its own sentence, and what is no film has its words elsewhere. */
    fun isTold(films: FilmTable): Boolean {
        val words = films[film]?.words?.takeUnless { it == FilmWords() } ?: return true
        val begins = words.seen.map { it.from } + words.heard.map { it.from }
        val ends = if (isEnd) words.seen.map { it.to } + words.heard.map { it.to } else emptyList()
        return (begins + ends).any(frames::contains)
    }

    fun untold(question: Int): MediaFault {
        val at = listOf(frames.first, frames.last).distinct().joinToString(" to ")
        val sentence =
            "film $film: question $question is answered at frame $at, and no line of its text begins there. " +
                "Write what is seen or heard at that moment."
        return film(film).has(Wrong.UNTOLD, sentence)
    }
}

private fun Target.moments(): List<FilmMoment> =
    when (this) {
        is Moment -> listOf(FilmMoment(clip, frame.give(within)))
        is Stretch -> listOf(FilmMoment(clip, from.give(within)), FilmMoment(clip, to.give(within), isEnd = true))
        is RegionAt -> listOf(FilmMoment(clip, frame..through))
        else -> parts().flatMap(Target::moments)
    }

private fun Int.give(frames: Int) = this - frames..this + frames
