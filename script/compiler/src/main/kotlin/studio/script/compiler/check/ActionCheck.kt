package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.Severity
import studio.script.compiler.bind.invalid
import studio.script.compiler.resolve.SeasonTree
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
    fun stops(tree: SeasonTree): List<Problem> =
        tree.episodes.flatMap { episode ->
            val bound = episode.bindings.overrides
            bound.choices.values
                .filter { it.present == Presentation.ACTION }
                .filter { choice -> choice.item.options.none { bound.targets[it.ref].orEmpty().any(::isThing) } }
                .map { invalid(it.block.ref, NOTHING) }
        }

    /** Words and a minute are typed into a tool. In the phone there is nothing to press that says them. */
    private fun isThing(target: Target): Boolean = target !is Target.Text && target !is Target.Time

    private const val NOTHING =
        "Nobody can answer this action, because no option names a thing to touch. Add targets = ['thread(...)'] to one"
}
