package studio.engine.paper

import studio.engine.session.SessionState
import studio.engine.world.EpisodeKey
import studio.script.model.story.QuoteTable

/** His own sentences, read out to him. [papers] are asked once for an evening, and never while a row is drawn. */
public class Quotes(
    private val papers: WrittenPapers,
) {
    @Volatile
    private var old: Pair<EpisodeKey, List<WrittenPaper>>? = null

    public suspend fun prepare(frame: SessionState) {
        if (old?.first != frame.episode) old = frame.episode to papers.earlier(frame)
    }

    /** What stands under this row, or nothing. The words of the story stand either way. */
    public fun at(
        frame: SessionState,
        seq: Int,
    ): Quoted? {
        val line = frame.view.pcOf(seq) ?: return null
        val quote =
            frame.view.pack
                ?.let(QuoteTable.TABLE::of)
                ?.values
                ?.find { it.at.pc == line } ?: return null
        // What he signs later tonight was not in the hand of whoever read this out.
        val tonight =
            frame.view
                .signatures()
                .filter { (row) -> row <= seq }
                .map { (_, paper) -> paper }
        val earlier = old?.takeIf { (evening) -> evening == frame.episode }?.second.orEmpty()
        val paper = (tonight + earlier).find { it.id == quote.paper } ?: return null
        val said = paper.lines.indices.filter { quote.says in paper.lines[it].says }
        val best = said.find { !paper.lines[it].struck } ?: said.firstOrNull()
        return best?.let { Quoted(paper, it) }
    }

    /** One line he wrote, on the paper it stands on. Its words are the ones he signed, never words made for this place. */
    public class Quoted internal constructor(
        public val paper: WrittenPaper,
        public val line: Int,
    ) {
        public val words: String get() = paper.lines[line].text
        public val struck: Boolean get() = paper.lines[line].struck
    }
}
