package studio.script.compiler.lower

import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.DeliverBinding.Step
import studio.script.compiler.resolve.Context
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.Segment
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SayMeta

/** Consume routes validated against this episode after resolving the choice context. */
internal fun Outcomes.lowerReply(
    beats: Beats,
    option: Option,
    context: Context,
    player: ContactId,
    say: String?,
    deliveries: Map<SourceRef, List<Step>>,
): List<Op> {
    val steps = deliveries[option.ref] ?: return lower(beats.split(option.outcome, context), player, say)
    val routes = steps.groupBy { it.beat }
    val origin = context.toIr()
    return buildList {
        if (say != null) add(Op.Say(player, Body.Text(say)))
        beats.forEachBeat(option.outcome, context) { number, parts ->
            val route = routes[number]
            val incoming = route?.firstOrNull() as? Step.Incoming
            if (incoming == null) {
                addAll(lower(parts, player, null))
            } else {
                val target = OpContext.InThread(incoming.thread)
                val destination = incoming.thread.takeUnless { target == origin }
                add(Op.Say(incoming.speaker, Body.Text(incoming.text), meta = SayMeta(deliverTo = destination)))
                // A trailing clause stays narration even when it resembles an event.
                val tail = route.getOrNull(1) as? Step.Here
                if (tail != null) addAll(lower(listOf(Segment("narration", tail.source)), player, null))
            }
        }
    }
}
