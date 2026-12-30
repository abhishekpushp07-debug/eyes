package studio.engine.paper

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.sitting.SittingReader
import studio.script.model.story.QuoteTable

/**
 * Every paper the player's road has written, as far as he has seen it, for one session. Those of tonight grow with the story,
 * those of finished evenings are rebuilt from the save.
 */
public class WrittenPapers internal constructor(
    private val tonight: (SessionState) -> PersistentList<WrittenPaper>,
    private val past: suspend (SessionState) -> PersistentList<WrittenPaper>?,
) {
    private class Evening(
        val frame: SessionState,
        val papers: PersistentList<WrittenPaper>,
    )

    @Volatile
    private var before: Evening? = null

    public constructor(session: TitleSession) : this(SittingReader(session)::papers, session::papersBefore)

    /** This episode's papers at this frame, the newest first. */
    public fun now(frame: SessionState): PersistentList<WrittenPaper> = tonight(frame)

    /** The papers of finished episodes, the newest first. The save is read once an evening, and again if that did not succeed. */
    public suspend fun earlier(frame: SessionState): PersistentList<WrittenPaper> {
        known(frame)?.let { return it }
        val papers = past(frame) ?: return persistentListOf()
        before = Evening(frame, papers)
        return papers
    }

    private fun known(frame: SessionState) = before?.takeIf { it.frame.isSameEvening(frame) }?.papers

    /**
     * His own sentence under this row of the story, or nothing: the words of the story stand either way. What was signed on an
     * earlier evening is found once [earlier] has been asked, for nothing is read while a row is drawn.
     */
    public fun quoted(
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
        val signed =
            frame.view
                .signatures()
                .filter { (row) -> row <= seq }
                .map { (_, paper) -> paper }
        val old = known(frame).orEmpty()
        val paper = (signed + old).find { it.id == quote.paper } ?: return null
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

/** An evening that is played again may come after other papers than the first time. */
private fun SessionState.isSameEvening(other: SessionState): Boolean =
    episode == other.episode && playback == other.playback

/** The session answers only for the frame it stands at, and the story goes on while the save is read. Null when it never stood still. */
private suspend fun TitleSession.papersBefore(frame: SessionState): PersistentList<WrittenPaper>? {
    repeat(TRIES) {
        val now = state.value.takeIf(frame::isSameEvening) ?: return null
        val papers = pastPapers(now)
        if (state.value === now) return papers
    }
    return null
}

private const val TRIES = 9
