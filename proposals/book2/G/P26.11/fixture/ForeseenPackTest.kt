package studio.script.compiler.bind

import org.junit.Assert.*
import org.junit.Test
import studio.engine.vm.*
import studio.engine.world.Pending
import studio.engine.world.World
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.ir.*
import studio.script.compiler.bind.ForeseenBinding as Binder

internal class ForeseenPackTest {
    private fun site(prompt: String, mode: Resolution = Resolution.COMMIT) = InteractionDef(
        Presentation.CARD, null, mode, prompt, null,
        listOf(OptionDef("Select"), OptionDef("Other"), OptionDef("Invalid", result = ChoiceResult.WRONG)),
    )
    private val route = listOf(Op.Ask(1), Op.Ask(0))
    private val sites = listOf(site("Next step"), site("First step"))
    private val rule = AnsweredBy("First", "Sel", "Next", 1)
    private val branch = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(FlagId("A"), false))), 2)

    private fun lower(
        ops: List<Op> = route,
        definitions: List<InteractionDef> = sites,
        link: AnsweredBy = rule,
    ): Binder.Result {
        val source = EpisodePack(ops = ops, interactions = definitions) { _, _ -> error("compiler executed a choice") }
        return Binder.lower(source, listOf(link), "release-1")
    }

    @Test fun branchBypassForwardReferenceAndDeadSiteFailOrder() {
        for (ops in listOf(listOf(branch) + route, route.reversed(), listOf(Op.Ask(1), Op.Lock("", true), Op.Ask(0)))) {
            assertEquals(Binder.Invalid("BIND_FORESEEN_ORDER"), lower(ops))
        }
        assertTrue(lower(listOf(Op.Ask(1), branch, Op.Ask(0))) is Binder.Bound)
    }

    @Test fun twoPrefixesForOneSitePreserveChainsAndDuplicateChecks() {
        val source = EpisodePack(ops = route + Op.Ask(2), interactions = sites + site("Last")) { _, _ -> null }
        val chain = listOf(rule, AnsweredBy("Next step", "O", "Last", 0))
        val issue = (Binder.lower(source, chain, "r") as Binder.Bound).issue
        assertEquals(listOf(0, 2), issue.links.map { it.implied.interaction })
        assertEquals(Binder.Invalid("BIND_FORESEEN_DUPLICATE"),
            Binder.lower(source, chain + rule.copy(later = "Next step"), "r"))
    }

    @Test fun ambiguousMissingAndNonmandatoryAnchorsRefusePublication() {
        assertEquals(Binder.Invalid("BIND_ANCHOR_AMBIGUOUS"), lower(definitions = sites + site("Next action")))
        assertEquals(Binder.Invalid("BIND_ANCHOR_NOT_FOUND"), lower(link = rule.copy(earlier = "Absent")))
        assertEquals(Binder.Invalid("BIND_FORESEEN_ORDER"),
            lower(definitions = listOf(sites.first(), site("First", Resolution.OPTIONAL))))
    }

    @Test fun wrongImpliedOptionAndBrokenControlFlowAreRejected() {
        assertEquals(Binder.Invalid("BIND_FORESEEN_WRONG"), lower(link = rule.copy(implied = 2)))
        assertEquals(Binder.Invalid("BIND_FORESEEN_OPTION"), lower(link = rule.copy(implied = -1)))
        for (op in listOf(Op.Ask(1), Op.Ask(2), Op.Jump(4), Op.Jump(-1))) {
            assertEquals(Binder.Invalid("BIND_FORESEEN_MAP"), lower(route + op))
        }
    }

    @Test fun packOrderAndActualOptionPositionsDriveResume() {
        val source = EpisodePack(ops = route, interactions = sites) { world, input ->
            val pick = input as Input.Choose
            check(world.pending.interaction == pick.interaction)
            val next = if (pick.interaction == 1) 0 else null
            val block = next?.let { Block.NeedsChoice(it) } ?: Block.Ended
            Step(World(Pending(next), world.score + 1 + pick.option), listOf(Emit(pick.interaction)), block)
        }
        val issue = (Binder.lower(source, listOf(rule), "release-1") as Binder.Bound).issue
        val linked = ForeseenPlan(issue)
        val session = requireNotNull(ForeseenChoices.bind(linked, source))
        val start = Step(World(Pending(1)), emptyList(), Block.NeedsChoice(1))
        val done = requireNotNull(session.choose(session.open(start), Input.Choose(1, 0)))
        assertEquals(Block.Ended, done.step.block)
        assertEquals(3, done.step.world.score)
        assertEquals(listOf(Emit(1), Emit(0)), done.emitted)
        val reader = requireNotNull(ForeseenChoices.bind(linked, source))
        val restored = requireNotNull(reader.resume(start, requireNotNull(session.save(done))))
        assertEquals(done.step.world.score, restored.step.world.score)
        assertEquals(done.step.world.pending.interaction, restored.step.world.pending.interaction)
        assertEquals(done.state.journal, restored.state.journal)
        assertEquals(done.step.block, restored.step.block)
        assertEquals(Block.NeedsChoice(0), session.choose(session.open(start), Input.Choose(1, 1))?.step?.block)
    }
}
