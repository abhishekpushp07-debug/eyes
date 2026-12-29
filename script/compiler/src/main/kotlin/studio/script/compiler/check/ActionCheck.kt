package studio.script.compiler.check

import studio.kernel.Problem
import studio.script.compiler.bind.invalid
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

/** An action has no buttons: the player answers it by what he touches in the phone. Without such a thing only the robot gets past. */
internal object ActionCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> =
        input.tree.episodes.flatMap { episode ->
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
