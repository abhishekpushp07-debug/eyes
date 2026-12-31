package studio.script.compiler.check

import studio.script.compiler.bind.written
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.story.Sitting
import studio.script.model.story.Sitting.MoveKind

/**
 * What an answer asks for has to fit on the table of its question, and be laid against a sentence that is there. Otherwise
 * the bench turns the right paper away for ever, and nobody has told the writer.
 */
internal class TableRules(
    private val move: Sitting.Move,
    private val question: InteractionDef,
    private val hours: TableHours,
) {
    private val named =
        question.options
            .flatMap { it.papers() }
            .filterIsInstance<Target.Against>()
            .map { it.claim.value }
            .distinct()

    fun check(): List<String> = unheard() + question.options.mapNotNull { option -> misfit(option) }

    /** The engine reads the record and nothing else. */
    private fun unheard(): List<String> =
        named.filter { hours.said(it)?.isEmpty() == true }.map { claim ->
            "\"${hours.quote(claim)}\" is not on the record by then, so every paper against it is turned away. " +
                "A claim quotes words that somebody with a seat says in the room, or that stand in a chat of this " +
                "sitting, between its from and this question. Let from begin before them, or quote others"
        }

    private fun misfit(option: OptionDef): String? =
        option.papers().firstNotNullOfOrNull { bare(it) ?: fault(it) }?.let { "\"${option.label}\" $it" }

    private fun bare(target: Target): String? =
        "names no sentence, so nobody can ever give it: write against(${named.firstOrNull()}, ${target.written()})"
            .takeIf { named.isNotEmpty() && target !is Target.Against }

    private fun fault(target: Target): String? {
        val thing = (target as? Target.Against)?.target ?: target
        val things = if (thing is Target.Sequence || thing is SetOf) thing.parts() else listOf(thing)
        return when {
            things.any { !it.isPaper() } -> "asks for something that cannot be laid on the table. A paper is $PAPERS"
            thing is Target.Sequence -> "asks for ${things.size} papers one after the other. $ORDER"
            move.kind == MoveKind.CHAIN -> places((thing as? SetOf)?.enough ?: ONE, things.size)
            else -> (thing as? SetOf)?.let(::single)
        }
    }

    private fun single(set: SetOf): String {
        if (set.enough == ONE) return "asks for one of several papers. Name each of them with an against(..) of its own"
        return "asks for ${set.enough} papers at once, and an exhibit is one. Name one paper, or make it a chain: " +
            "tool = \"chain\" at its [[choice]], and kind = \"chain\" with voices = ${set.enough} here"
    }

    /** Every place of a chain is filled before he can hand it in, and it has one for each voice. */
    private fun places(
        least: Int,
        most: Int,
    ): String? {
        if (move.voices < PAIR || move.voices in least..most) return null
        val papers = if (least == ONE) "1 paper" else "$least papers at once"
        val way =
            if (least <
                PAIR
            ) {
                "Name ${move.voices} papers"
            } else {
                "Write voices = $least here, or name ${move.voices}"
            }
        return "asks for $papers, and this table has ${move.voices} places. $way"
    }

    /** Words marked in a paper come with it. */
    private fun Target.isPaper(): Boolean =
        when (this) {
            is Target.Pin, is Target.File, is Target.Line, is LogRowTarget, is Target.Message, is Target.Thread -> true
            is Phrase -> of.isPaper()
            else -> false
        }

    private companion object {
        const val ONE = 1
        const val PAIR = 2
        const val ORDER = "A table has no order, so write set(..) in a chain"
        const val PAPERS = "pin(..), file(..), line(..), row(..), message(..) or thread(..)"
    }
}
