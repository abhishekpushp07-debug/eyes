package studio.engine.paper

import studio.engine.query.routeAnswer
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.story.Clauses
import studio.script.model.story.Statement
import studio.script.model.story.question

/** Reads a statement for the player, clause by clause, and signs it for him. */
public class StatementReader(
    private val owner: TitleSession,
) {
    /** The page the open question asks for, with everything he has written on it. */
    public class Writing internal constructor(
        public val ask: Int,
        public val kind: Statement.Kind,
        public val form: Statement.Paper?,
        public val words: Int?,
        public val page: Composition,
    )

    /** What became of the attempt to sign a statement. */
    public enum class Signing {
        SENT,

        /** Nothing stands on the page. */
        EMPTY,

        /** The paper itself refuses: [Composition.missing] says why. */
        MISSING,

        /** The question is no longer the one the page was opened for. */
        STALE,
    }

    /** The page as he left it, also from before the phone was closed. One the story pushed back comes back as it was given. */
    public fun open(frame: SessionState): Writing? {
        val prompt = frame.interaction?.takeIf { it.present == Presentation.TOOL } ?: return null
        val statement = frame.view.pack?.statement(prompt.index) ?: return null
        val begun =
            frame.viewState.player.writing
                ?.takeIf { it.ask == prompt.index }
        val page = Composition.draft(statement, begun?.picked ?: given(prompt.index))
        return Writing(prompt.index, statement.kind, statement.paper, statement.words, page)
    }

    /**
     * [send] gets the answer his name stands under. When he has just come back the story may still be telling the lines before its
     * question: then nobody takes the answer yet, and his name stands all the same.
     */
    public fun sign(
        frame: SessionState,
        page: Composition,
        send: (Input.Submit) -> Unit,
    ): Signing {
        val ask = frame.interaction?.index ?: return Signing.STALE
        if (frame.view.pack?.statement(ask) != page.statement) return Signing.STALE
        if (page.places.all { it.standing == null }) return Signing.EMPTY
        if (page.missing.isNotEmpty()) return Signing.MISSING
        val answer = Input.Submit(ask, page.answer)
        val taken =
            if (frame.decisionContext == null && frame.stillAsks(ask)) {
                send(answer)
                true
            } else {
                owner.routeAnswer(frame, answer, {}, send)
            }
        return if (taken) Signing.SENT else Signing.STALE
    }

    private fun given(ask: Int): List<String> {
        val last = owner.journal.inputs.lastOrNull { it is Input.Submit && it.interaction == ask } as? Input.Submit
        return (last?.target as? ClauseTarget)?.picked.orEmpty()
    }
}

internal fun EpisodePack.statement(ask: Int): Statement? =
    Clauses.TABLE
        .of(this)
        ?.values
        ?.find { question(it.at) == ask }
