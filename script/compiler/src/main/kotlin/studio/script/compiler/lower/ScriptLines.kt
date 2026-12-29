package studio.script.compiler.lower

import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.ScriptWords
import studio.script.compiler.bind.TargetScope
import studio.script.compiler.bind.invalid
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.StoryLine

/** Finds what a writer points at in one episode: the instruction that plays a line, or a thing an answer can name. */
internal class ScriptLines(
    private val anchors: Anchors,
    file: BindingFile,
    ops: List<Op>,
    refs: List<SourceRef>,
) : ScriptWords {
    private val scope = TargetScope(anchors, file, anchors.tree.apps)

    // A change of place carries the reference of the line behind it. The line itself is what the writer means.
    private val played =
        refs.indices
            .filter { ops[it] !is Op.Enter }
            .reversed()
            .associateBy { refs[it] }

    override fun line(
        words: String,
        ref: SourceRef,
    ): Outcome<StoryLine> =
        anchors.at(words, ref).flatMap { item ->
            val pc = played[item.ref]
            if (pc == null) {
                Outcome.Err(listOf(invalid(ref, "This line is never played")))
            } else {
                Outcome.Ok(StoryLine(anchors.tree.season.id, anchors.episode.number, pc))
            }
        }

    override fun target(
        words: String,
        ref: SourceRef,
    ): Outcome<Target> =
        scope.target(words.trim(), ref)?.let { Outcome.Ok(it) }
            ?: Outcome.Err(listOf(invalid(ref, "Nothing in the episode answers to these words")))
}

/** The same for a file of the whole title: `e2 pin(P07)`, or `s2 e1 pin(P07)` in a title of several seasons. */
internal class TitleLines(
    private val seasons: List<CheckedSeason>,
) : ScriptWords {
    private val open = mutableMapOf<LoweredEpisode, ScriptLines>()

    override fun line(
        words: String,
        ref: SourceRef,
    ): Outcome<StoryLine> = at(words, ref, ScriptLines::line)

    override fun target(
        words: String,
        ref: SourceRef,
    ): Outcome<Target> = at(words, ref, ScriptLines::target)

    private fun <T> at(
        words: String,
        ref: SourceRef,
        find: ScriptLines.(String, SourceRef) -> Outcome<T>,
    ): Outcome<T> {
        val match = place.matchEntire(words) ?: return fault(ref, "Put the episode in front, as in 'e2 $words'")
        val (id, number, rest) = match.destructured
        val season =
            seasons.singleOrNull { id.isEmpty() || it.tree.season.id.value == id }
                ?: return fault(ref, if (id.isEmpty()) "Name the season too, as in 's1 $words'" else "No season '$id'")
        val episode =
            season.tree.episodes.find { it.number == number.toIntOrNull() }
                ?: return fault(ref, "Season ${season.tree.season.id} has no episode $number")
        val lowered =
            season.episodes.find { it.pack.header.episode == episode.number }
                ?: return fault(ref, "Episode $number has mistakes of its own, so its lines cannot be found yet")
        val lines =
            open.getOrPut(lowered) {
                val file = episode.bindings.overrides.file ?: BindingFile.none
                ScriptLines(Anchors(season.tree, episode), file, lowered.pack.ops, lowered.sources.refs)
            }
        return lines.find(rest, ref)
    }

    private fun fault(
        ref: SourceRef,
        message: String,
    ) = Outcome.Err(listOf(invalid(ref, message)))

    companion object {
        /** Season, episode and the words that name the line. */
        val place: Regex = Regex("""(?:([a-z0-9-]+) )?e(\d+) (.+)""")
    }
}
