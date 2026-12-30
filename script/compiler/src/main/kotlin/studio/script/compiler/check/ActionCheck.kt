package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.bind.invalid
import studio.script.compiler.report.Asking
import studio.script.compiler.report.head
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ThreadKind
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/**
 * An action has no buttons: the player answers it by what he touches in the phone. Without such a thing only the robot gets
 * past. A draft may still be on its way there, a release may not.
 */
internal object ActionCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        stops(input.tree).map { it.copy(severity = Severity.WARNING) }

    /** The same as what keeps a release from being built. */
    fun stops(tree: SeasonTree): List<Problem> {
        val unopened = unopened(tree)
        return tree.episodes.flatMap { episode ->
            val bound = episode.bindings.overrides
            bound.choices.values
                .filter { it.present == Presentation.ACTION }
                .filter { choice ->
                    choice.item.options.none { option ->
                        bound.targets[option.ref].orEmpty().any { isThing(it, unopened) }
                    }
                }.map { invalid(it.block.ref, NOTHING) }
        }
    }

    /**
     * What a tool alone takes is no thing to touch: words, a minute, a place in a film. `abilities.tsv` says so in the rows ANSWER,
     * and of a hand that is still to come [AnswerHands] speaks. A conversation has a row to press, and a group a page to read,
     * but not every kind, see [unopened].
     */
    private fun isThing(
        target: Target,
        unopened: Set<String>,
    ): Boolean = if (target is Target.Thread) target.id.value !in unopened else Asking.ACTION.plans(target.head)

    /** An old conversation lies in a file, and a call is no chat. All others answer when the player opens them (RouteHost). */
    fun unopened(tree: SeasonTree): Set<String> =
        tree.cast.threads
            .filter { it.kind in UNOPENED }
            .mapTo(mutableSetOf()) { it.id.value }

    private val UNOPENED = setOf(ThreadKind.ARCHIVE, ThreadKind.APP, ThreadKind.CALL)

    private const val NOTHING =
        "Nobody can answer this action, because no option names a thing to touch. Add targets = ['thread(...)'] to one"
}
