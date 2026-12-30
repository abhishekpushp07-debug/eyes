package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.bind.invalid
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
        val kinds = tree.cast.threads.associate { it.id to it.kind }
        return tree.episodes.flatMap { episode ->
            val bound = episode.bindings.overrides
            bound.choices.values
                .filter { it.present == Presentation.ACTION }
                .filter { choice ->
                    choice.item.options.none {
                        bound.targets[it.ref].orEmpty().any { target ->
                            isThing(target, kinds)
                        }
                    }
                }.map { invalid(it.block.ref, NOTHING) }
        }
    }

    /**
     * Words and a minute are typed into a tool. In the phone there is nothing to press that says them. A conversation has a
     * row to press, and a group a page to read, but not every kind: an old one lies in a file, and a call is no chat.
     */
    private fun isThing(
        target: Target,
        kinds: Map<ThreadId, ThreadKind>,
    ): Boolean =
        when (target) {
            is Target.Text, is Target.Time -> false
            is Target.Thread -> kinds[target.id] !in UNOPENED
            else -> true
        }

    /** All others answer when the player opens them (RouteHost), or reads the page of the group to its end. */
    private val UNOPENED = setOf(ThreadKind.ARCHIVE, ThreadKind.APP, ThreadKind.CALL)

    private const val NOTHING =
        "Nobody can answer this action, because no option names a thing to touch. Add targets = ['thread(...)'] to one"
}
