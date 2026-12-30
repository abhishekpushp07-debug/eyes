package studio.engine.paper

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.world.Answered
import studio.engine.world.AttemptState
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.story.Clauses
import studio.script.model.story.Statement
import studio.script.model.story.question

/** What he has signed in this episode, as far as he has seen it taken, the newest first. A page pushed back is no paper. */
internal fun RevealedWorld.signedStatements(): List<WrittenPaper> = signatures().map { (_, paper) -> paper }

/** The same with the row at which each was signed. */
internal fun RevealedWorld.signatures(): List<Pair<Int, WrittenPaper>> {
    val pack = pack ?: return emptyList()
    return Clauses.TABLE
        .of(pack)
        ?.values
        .orEmpty()
        .mapNotNull { statement ->
            val ask = pack.question(statement.at) ?: return@mapNotNull null
            val signature = signature(ask) ?: return@mapNotNull null
            pack.signed(this, statement, ask, signature)?.let { signature.seq to it }
        }.sortedByDescending { (seq) -> seq }
}

/** The machine takes a signature before its first row is on the screen. Until then nobody has it. */
private fun RevealedWorld.signature(ask: Int): Answered? {
    val attempt = raw.pending.attempt(ask)
    val last = attempt.answers.lastOrNull()?.takeIf { attempt.state == AttemptState.RESOLVED } ?: return null
    return last.takeIf { minOf(it.seq, raw.seq) <= revealed }
}

private fun EpisodePack.signed(
    view: RevealedWorld,
    statement: Statement,
    ask: Int,
    answer: Answered,
): WrittenPaper? {
    val form = statement.paper ?: return null
    // Whoever answers through the list of options signs the writer's example, and so does a page none of whose sentences are left.
    val example = interactions[ask].options[answer.option].targets.firstOrNull()
    val pages = listOfNotNull(answer.given, example).filterIsInstance<ClauseTarget>()
    val page = pages.map { Composition.of(statement, it.picked) }.firstOrNull { it.lines.isNotEmpty() }
    val his =
        page?.written.orEmpty().map { (clause, struck) ->
            WrittenPaper.Line(clause.text, form.by, struck = struck, says = clause.says.toPersistentList())
        }
    val lines = form.head.printed() + his + form.foot.printed()
    val signature = WrittenPaper.Signature(form.by, answer.clock)
    return WrittenPaper(
        form.id,
        WrittenPaper.Kind.STATEMENT,
        form.title,
        view.raw.episode,
        lines.toPersistentList(),
        signature,
    )
}

internal fun List<String>.printed(): List<WrittenPaper.Line> = map { WrittenPaper.Line(it) }
