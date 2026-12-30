package studio.script.compiler.bind

import kotlin.test.Test
import kotlin.test.assertFailsWith
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.resolve.TimeResolver
import studio.script.compiler.sem.EventDef
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal class RealtimeBindingTest {
    private val ref = SourceRef("fixture", 2)
    private val other = ref.copy(line = 4)
    private val end = Op.Lock("end", true)
    private val option = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "A", "", emptyList(), ref)
    private val choice = Item.Choice("Q", listOf(option), ref)
    private val ask = Step(11, null, question = Blocking(true, 5_000))
    private val route = Route(1, listOf(Step(10, 100), ask, Step(12, 102)))
    private val fresh = SpanInput(emptySet(), setOf(0), emptySet())
    private val exhausted = fresh.copy(attemptedInteractions = setOf(1))
    private val proof = SpanProof(11, ref, 2, DeadlineFields(5, "none"), listOf(fresh))
    private val prefix = listOf(Op.Hold(1), Op.Enter(OpContext.InScene), Op.Ask(0))
    private val tail = listOf(Op.Page(0), Op.Ask(1), Op.Hold(1))

    private fun pack(
        suffix: List<Op> = tail,
        second: Resolution = Resolution.COMMIT,
        parsed: Item.Choice = choice,
    ): SpanProgram {
        val first = Item.Message("01:40", "A", "X", false, ref.copy(line = 1))
        val close = Item.Notif("01:42 · X", ref.copy(line = 8))
        val items = listOf(first, parsed, choice.copy(ref = other), close)
        val episode = EpisodeAst(1, "", StoryDate(1970, 1, 1), "", items)
        val classify: (String) -> EventDef? = { null }
        val times = checkNotNull(TimeResolver.resolve(episode, classify).getOrNull())
        val sources = listOf(first.ref, ref, ref) + suffix.map { if (it is Op.Ask) other else close.ref }
        fun question(mode: Resolution) =
            InteractionDef(Presentation.REPLY, null, mode, "Q", null, listOf(OptionDef("A")))
        return SpanProgram(episode, times, classify, prefix + suffix, sources,
            listOf(question(Resolution.COMMIT), question(second)), 1)
    }

    private fun bind(
        program: SpanProgram,
        input: SpanProof = proof,
        routes: List<Route> = listOf(route),
        proofs: Map<Pair<Int, Int>, SpanProof> = mapOf((1 to 1) to input),
    ) = bindResolvedRealtime(10, 102, 120_000, routes, program, proofs)

    private fun reject(
        code: String = "BIND_TIMEOUT_NO_PATH",
        id: Int = 1,
        index: Int = 1,
        block: () -> Unit,
    ) {
        val failure = assertFailsWith<SpanTimeout> { block() }
        check(failure.route == id && failure.index == index && failure.message == "BIND_SPAN_TIMEOUT")
        check(failure.problems.single() == Problem(ProblemCode.BIND_INVALID, Severity.ERROR, code, ref))
    }

    @Test fun theSameAskNeedsEveryReachableHistory() {
        val same = pack()
        val ending = pack(tail + end)
        check(bind(same).single().route == 1)
        reject { bind(same, proof.copy(reachable = listOf(exhausted))) }
        for (order in listOf(listOf(fresh, exhausted), listOf(exhausted, fresh))) {
            val mixed = proof.copy(reachable = order)
            reject { bind(same, mixed) }
            check(bind(ending, mixed).single().lengthMs == 120_000L)
        }
    }

    @Test fun oneInvalidOccurrenceRejectsEveryReportInEitherRouteOrder() {
        val bad = proof.copy(reachable = listOf(exhausted))
        val proofs = mapOf((1 to 1) to proof, (2 to 1) to bad)
        val routes = listOf(route, route.copy(id = 2))
        val same = pack()
        for (order in listOf(routes, routes.reversed())) {
            reject(id = 2) { bind(same, routes = order, proofs = proofs) }
            check(bind(pack(tail + end), routes = order, proofs = proofs).map { it.route } == order.map { it.id })
        }
        val repeated = route.copy(steps = route.steps.take(2) + ask + route.steps.last())
        reject(index = 2) {
            bind(same, routes = listOf(repeated), proofs = mapOf((1 to 1) to proof, (1 to 2) to bad))
        }
    }

    @Test fun sourceChoiceMustStillMatchTheLoweredOption() {
        val changed = choice.copy(options = listOf(option.copy(kind = OptionKind.X, result = OptionResult.WRONG)))
        val select = proof.copy(fields = DeadlineFields(5, "A"))
        check(bind(pack(), select).single().route == 1)
        reject("BIND_DEADLINE_INVALID") { bind(pack(parsed = changed), select) }
        val same = pack()
        reject("BIND_DEADLINE_INVALID") { bind(same.copy(times = same.times - ref)) }
        reject("BIND_DEADLINE_INVALID") { bind(same.copy(program = listOf(Op.Hold(1), Op.Ask(0), Op.Ask(0)) + tail)) }
    }

    @Test fun noMissingOrMisdirectedProofCanPass() {
        val same = pack()
        fun denied(block: () -> Unit) {
            check(assertFailsWith<IllegalArgumentException> { block() }.message == "BIND_SPAN_TIMEOUT")
        }
        denied { bind(same, proofs = emptyMap()) }
        denied { bind(same, proof.copy(reachable = emptyList())) }
        denied { bind(same, proof.copy(stepId = 12)) }
        denied { bind(same, proof.copy(pc = 1)) }
        denied { bind(same, proof.copy(ref = other)) }
        denied { bind(same, proof.copy(fields = DeadlineFields(6, "none"))) }
        val inherited = route.copy(steps = listOf(route.steps.first(), ask.copy(question = Blocking(true)),
            route.steps.last()))
        check(bind(same, proof.copy(fields = DeadlineFields(null, "none")), listOf(inherited)).size == 1)
    }

    @Test fun timedStepAndResolvedSourceMustAgree() {
        val same = pack()
        fun at(minute: Int) = route.copy(steps = listOf(route.steps.first(), ask.copy(minute = minute),
            route.steps.last()))
        check(bind(same, routes = listOf(at(100))).size == 1)
        val stale = assertFailsWith<IllegalArgumentException> { bind(same, routes = listOf(at(101))) }
        check(stale.message == "BIND_SPAN_TIMEOUT")
        val clock = proof.copy(fields = DeadlineFields("01:41", "none"))
        val timed = at(100).copy(steps = listOf(route.steps.first(),
            ask.copy(minute = 100, question = Blocking(true)), route.steps.last()))
        check(bind(same, clock, listOf(timed)).size == 1)
        reject("BIND_DEADLINE_LATE") {
            bind(same, proof.copy(fields = DeadlineFields("01:43", "none")), listOf(timed))
        }
    }

    @Test fun flagsAndCompletedPagesStayWithTheirAttemptHistory() {
        val jump = Op.JumpUnless(checkNotNull(FlagExpr.parse("A").getOrNull()), 5)
        val guarded = pack(listOf(jump, end) + tail)
        val flagged = exhausted.copy(flags = setOf(FlagId("A")))
        check(bind(guarded, proof.copy(reachable = listOf(flagged))).size == 1)
        reject { bind(guarded, proof.copy(reachable = listOf(flagged, exhausted))) }
        val unopened = exhausted.copy(completedPages = emptySet())
        check(bind(guarded, proof.copy(reachable = listOf(unopened))).size == 1)
    }

    @Test fun nonBlockingStepsCannotRescueTheSpan() {
        for (suffix in listOf(listOf(Op.Ask(0)), listOf(Op.Lock("hold", false)), listOf(Op.Ask(1), Op.Page(0)))) {
            reject { bind(pack(suffix, Resolution.OPTIONAL)) }
            check(bind(pack(suffix + end, Resolution.OPTIONAL)).size == 1)
        }
    }
}
