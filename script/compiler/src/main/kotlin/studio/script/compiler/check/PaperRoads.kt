package studio.script.compiler.check

import studio.kernel.AssetId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.FileGate
import studio.script.compiler.bind.line
import studio.script.compiler.bind.paper
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target

/**
 * Whether some road brings one line of the episode before another. A flag is never taken back, so all a road has to do is to
 * keep the promises of the branches it goes through.
 */
internal class PaperRoads(
    private val anchors: Anchors,
    private val episode: LoweredEpisode,
) {
    private val ops = episode.pack.ops
    private val questions = episode.pack.interactions
    private val asked = ops.indices.mapNotNull { pc -> (ops[pc] as? Op.Ask)?.let { it.interaction to pc } }.toMap()

    /** The place of a question among the lines of the episode. */
    fun ask(question: Int): Int = asked[question] ?: NEVER

    /** The place at which it is over. A question that waits is over where it stands. */
    fun shut(question: Int): Int = questions.getOrNull(question)?.closesAt ?: ask(question)

    /** False only for a paper that no road puts into the player's hands [before] this line, which is where he lays it last. */
    fun holds(
        paper: Target,
        question: Int,
        before: Int = shut(question),
    ): Boolean {
        opening(paper)?.let { files -> return files.any { holds(Target.File(it), question, before) } }
        val given = place(paper)
        return given < before && meets(given, ask(question))
    }

    /** The files that open the old conversation in which [paper] stands. Null: it is no line of one. */
    fun opening(paper: Target): List<AssetId>? = anchors.tree.opening(paper, anchors.directory)

    /** Whether one play can pass both lines, [from] before [to]. */
    fun meets(
        from: Int,
        to: Int,
    ): Boolean {
        val before = terms(from)
        return terms(to).none { later ->
            val opposite = FlagExpr.Term(later.flag, !later.negated)
            opposite in before && (later.negated || !set(later.flag, from, to))
        }
    }

    private fun set(
        flag: FlagId,
        from: Int,
        to: Int,
    ): Boolean =
        asked.any { (question, pc) ->
            pc < to && shut(question) >= from && questions[question].options.any { flag in it.flags }
        }

    /** What must be true on every road that passes this line. */
    private fun terms(place: Int): List<FlagExpr.Term> =
        ops.withIndex().flatMap { (pc, op) ->
            if (op is Op.JumpUnless && place > pc && place < op.to) op.expr.terms else emptyList()
        }

    private fun place(paper: Target): Int =
        when (paper) {
            is Phrase -> place(paper.of)
            is Target.Pin -> pin(paper.id)
            is Target.Message -> anchors.line(paper)?.let { place(it.ref) } ?: ALWAYS
            else -> paper.paper()?.let(::file) ?: ALWAYS
        }

    private fun pin(id: PinId): Int {
        val given = anchors.tree.pins.pins[id] ?: return NEVER
        return from(given.episode) { given.pin.ref }
    }

    private fun file(id: AssetId): Int =
        when (
            val gate =
                anchors.directory
                    ?.byId
                    ?.get(id)
                    ?.gate
        ) {
            is FileGate.Pin -> pin(gate.id)
            is FileGate.Point -> from(gate.episode) { point(gate.anchor)?.ref }
            FileGate.Always, null -> ALWAYS
        }

    private fun point(anchor: String): Item? = anchors.at(anchor, SourceRef(anchor, FIRST)).getOrNull()

    /** What an earlier episode gives is in his hands. What a later one gives is not. */
    private fun from(
        given: Int,
        ref: () -> SourceRef?,
    ): Int =
        when {
            given < anchors.episode.number -> ALWAYS
            given > anchors.episode.number -> NEVER
            else -> ref()?.let(::place) ?: NEVER
        }

    private fun place(ref: SourceRef): Int = episode.sources.refs.indexOf(ref)

    private companion object {
        const val ALWAYS = -1
        const val FIRST = 1
        const val NEVER = Int.MAX_VALUE
    }
}
