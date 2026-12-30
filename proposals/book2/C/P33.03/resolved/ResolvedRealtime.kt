package studio.script.compiler.bind

import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.sem.EventDef
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution

/** One lowering and its TimeResolver output. The enumerator owns coverage of reachable states. */
internal data class SpanProgram(
    val episode: EpisodeAst,
    val times: Map<SourceRef, StoryInstant>,
    val classify: (String) -> EventDef?,
    val program: List<Op>,
    val refs: List<SourceRef>,
    val interactions: List<InteractionDef>,
    val pageCount: Int,
)

internal data class SpanInput(
    val flags: Set<FlagId>,
    val completedPages: Set<Int>,
    val attemptedInteractions: Set<Int>,
)

internal data class SpanProof(
    val stepId: Int,
    val ref: SourceRef,
    val pc: Int,
    val fields: DeadlineFields,
    val reachable: List<SpanInput>,
)

internal class SpanTimeout(val route: Int, val index: Int, val problems: List<Problem>) :
    IllegalArgumentException("BIND_SPAN_TIMEOUT")

/** Key by route id and occurrence index. A shared step or instruction does not imply shared history. */
internal fun bindResolvedRealtime(
    anchor: Int,
    untilMinute: Int,
    capMs: Long,
    routes: List<Route>,
    pack: SpanProgram,
    proofs: Map<Pair<Int, Int>, SpanProof>,
): List<SpanReport> = bindRealtime(anchor, untilMinute, capMs, routes) { route, index ->
    val proof = proofs[route.id to index] ?: return@bindRealtime false
    val step = route.steps[index]
    if (proof.stepId != step.id || proof.reachable.isEmpty() || pack.pageCount < 0) return@bindRealtime false
    val ask = pack.program.getOrNull(proof.pc) as? Op.Ask ?: return@bindRealtime false
    if (pack.refs.getOrNull(proof.pc) != proof.ref) return@bindRealtime false
    val deadline = step.question?.deadlineMs
    val inherited = deadline == null && proof.fields.deadline == null
    val fields = if (inherited) {
        proof.fields.copy(deadline = StoryInstant(untilMinute.toLong()).clock.format())
    } else proof.fields
    proof.reachable.all { state ->
        val bound = DeadlineBinding.bindResolved(
            fields, proof.ref, pack.episode, pack.times, pack.classify, pack.program, pack.refs,
            pack.interactions, state.flags,
            ContinuationState(pack.pageCount, state.completedPages, state.attemptedInteractions),
        )
        when (bound) {
            is Outcome.Err -> throw SpanTimeout(route.id, index, bound.problems)
            is Outcome.Ok -> pack.interactions[ask.interaction].resolve == Resolution.COMMIT &&
                bound.value.seconds?.times(1_000L) == deadline &&
                (!inherited || bound.value.closesAt?.epochMinute == untilMinute.toLong()) &&
                (step.minute == null || step.minute.toLong() == pack.times[proof.ref]?.epochMinute)
        }
    }
}
