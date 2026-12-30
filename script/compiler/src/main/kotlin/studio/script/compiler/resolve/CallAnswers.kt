package studio.script.compiler.resolve

import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.EventKinds
import studio.script.compiler.sem.Present
import studio.script.compiler.sem.ResolveMode
import studio.script.model.Cast
import studio.script.model.TitleManifest

/** What the answers of a question do to the call in which it is asked. [bound] is what the binding says about the question. */
internal class CallAnswers(
    private val manifest: TitleManifest,
    cast: Cast,
    private val bound: (SourceRef) -> ResolveMode? = { null },
) {
    /** An answer that hangs up on [who]. It is the [last] word when nobody speaks after it and the question is settled. */
    class HangUp(
        val who: String,
        val ref: SourceRef,
        val last: Boolean,
    )

    private val beats = Beats(manifest, cast)

    fun hangUps(
        question: Item.Choice,
        context: Context,
    ): List<HangUp> {
        val mode = mode(question, context)
        return question.options.mapNotNull { option ->
            val said = beats.split(option.outcome, context)
            val end = said.firstOrNull { it.event?.kind == EventKinds.CALL_ENDED } ?: return@mapNotNull null
            val who =
                end.event
                    ?.fields
                    ?.get("who")
                    .orEmpty()
            HangUp(who, option.ref, last = end === said.last() && mode.settledBy(option))
        }
    }

    /** The answers in which a phone rings, dials or was missed. What comes after a ring has no room there. */
    fun rings(
        question: Item.Choice,
        context: Context,
    ): List<SourceRef> =
        question.options
            .filter { option -> beats.split(option.outcome, context).any { it.event?.kind in RINGS } }
            .map { it.ref }

    /** Every road out of the question has hung up. Whoever may walk away from it has not. */
    fun allHangUp(
        question: Item.Choice,
        context: Context,
    ): Boolean {
        val mode = mode(question, context)
        val ended = hangUps(question, context).map { it.ref }
        val roads = question.options.filter { mode.settledBy(it) }
        return mode != ResolveMode.PATIENCE && roads.isNotEmpty() && roads.all { it.ref in ended }
    }

    private fun mode(
        question: Item.Choice,
        context: Context,
    ): ResolveMode =
        bound(question.ref)
            ?: ResolveMode.infer(question, Present.infer(question, context, manifest.vocab), manifest.meters)

    private fun ResolveMode.settledBy(option: Option): Boolean =
        when (this) {
            ResolveMode.COMMIT -> true
            ResolveMode.RETRY -> option.result != OptionResult.WRONG
            ResolveMode.PATIENCE -> option.result == OptionResult.RIGHT
        }

    private companion object {
        val RINGS = setOf(EventKinds.CALL_INCOMING, EventKinds.CALL_DIALING, EventKinds.CALL_MISSED)
    }
}
