package studio.engine

import org.junit.Assert.*
import org.junit.Test
import studio.engine.vm.ForeseenPlan
import studio.engine.vm.ForeseenPlan.Chosen
import studio.engine.vm.ForeseenPlan.Foreseen
import studio.script.compiler.bind.DeliveryOrder
import studio.script.compiler.bind.ForeseenBinding as Binder
import studio.script.model.ir.ForeseenIssue.Pick

internal class ForeseenTest {
    private val graph = listOf(listOf(1), listOf(2), listOf(1, 3), emptyList())
    private val first = Binder.Site("a", 1, 7, listOf(Binder.Option("x", "Choose x"), Binder.Option("y", "Choose y")))
    private val second = Binder.Site("b", 3, 2, listOf(Binder.Option("n", "No", true), Binder.Option("s", "Set")))
    private val rule = Binder.Request("a", "Choose x", "b", "s")
    private fun bind(
        rules: List<Binder.Request> = listOf(rule),
        edges: List<List<Int>> = graph,
        sites: List<Binder.Site> = listOf(first, second),
    ) = Binder.bind("fixture", requireNotNull(DeliveryOrder.build(0, edges)), sites, rules)

    private val plan = ForeseenPlan((bind() as Binder.Bound).issue)
    private data class World(val step: Int = 0, val effect: Int = 0, val delivered: String = "")
    private fun cursor(w: World) = listOf(7, 2).getOrNull(w.step)
    private fun reduce(w: World, pick: Pick): World? {
        if (cursor(w) != pick.interaction || pick.option !in 0..1) return null
        val option = (if (w.step == 0) first else second).options[pick.option]
        return World(w.step + 1, w.effect + pick.option, w.delivered + option.label)
    }

    private val start = plan.begin(World())
    private val linked = requireNotNull(plan.advance(start, 7, Chosen(Pick(7, 0)), ::reduce))

    @Test fun automaticDeliversAndReplayUsesTheSameReducer() {
        val auto = requireNotNull(plan.automatic(linked, 2))
        val final = requireNotNull(plan.advance(linked, 2, auto, ::reduce))
        assertEquals(World(2, 1, "Choose xSet"), final.world)
        assertEquals(Foreseen(Pick(7, 0), Pick(2, 1)), final.journal.last())
        val replay = requireNotNull(plan.restore(final, World(), ::cursor, ::reduce))
        assertEquals(final.world, replay.world)
        assertEquals(final.world.hashCode(), replay.world.hashCode())
        assertEquals(final.journal, replay.journal)
        assertNull(plan.restore(final, World(), { 2 }, ::reduce))
    }

    @Test fun choiceOnlyRestoreMustNotSilentlyDropATrailingSend() {
        val sent = requireNotNull(plan.continueAfterSend(linked) { it.copy(delivered = it.delivered + "!") })
        assertEquals(linked.journal, sent.journal)
        assertNotEquals(linked.world, sent.world)
        assertNull(plan.restore(sent, World(), ::cursor, ::reduce))
        assertEquals(linked.world, plan.restore(linked, World(), ::cursor, ::reduce)?.world)
    }

    @Test fun laterAutomaticChoiceStillRequiresTheFullJournalAfterSend() {
        val sent = requireNotNull(plan.continueAfterSend(linked) { it.copy(delivered = it.delivered + "!") })
        val entry = requireNotNull(plan.automatic(sent, 2))
        val final = requireNotNull(plan.advance(sent, 2, entry, ::reduce))
        assertEquals("Choose x!Set", final.world.delivered)
        assertNull(plan.restore(final, World(), ::cursor, ::reduce))
    }

    @Test fun otherAnswerAndAbsentBindingLeavePromptOpen() {
        val other = requireNotNull(plan.advance(start, 7, Chosen(Pick(7, 1)), ::reduce))
        assertNull(plan.automatic(other, 2))
        assertNotNull(plan.advance(other, 2, Chosen(Pick(2, 1)), ::reduce))
        val plain = ForeseenPlan((bind(emptyList()) as Binder.Bound).issue)
        val state = requireNotNull(plain.advance(plain.begin(World()), 7, Chosen(Pick(7, 0)), ::reduce))
        assertNull(plain.automatic(state, 2))
    }

    @Test fun failedOrForgedStepsCannotCommit() {
        assertNull(plan.advance(linked, 2, Chosen(Pick(2, 1)), ::reduce))
        assertNull(plan.advance(linked, 2, Foreseen(Pick(7, 1), Pick(2, 1)), ::reduce))
        assertNull(plan.advance(start, 7, Chosen(Pick(7, 3)), ::reduce))
        assertNull(plan.advance(linked, 2, requireNotNull(plan.automatic(linked, 2))) { _, _ -> null })
        assertEquals(1, linked.journal.size)
        assertNull(ForeseenPlan((bind() as Binder.Bound).issue).automatic(linked, 2))
        assertNull(ForeseenPlan((bind() as Binder.Bound).issue).restore(linked, World(), ::cursor, ::reduce))
    }

    @Test fun latestVisitControlsTheAnswer() {
        val retried = requireNotNull(plan.advance(linked, 7, Chosen(Pick(7, 1))) { w, _ -> w })
        assertNull(plan.automatic(retried, 2))
        assertNotNull(plan.automatic(linked, 2))
    }

    @Test fun forwardBypassAndUnreachableSitesFail() {
        val error = Binder.Invalid("BIND_FORESEEN_ORDER")
        assertEquals(error, bind(listOf(rule.copy(earlier = "b", later = "a"))))
        assertEquals(error, bind(edges = listOf(listOf(1, 2)) + graph.drop(1)))
        assertEquals(error, bind(edges = graph.take(2) + listOf(listOf(1), emptyList())))
        assertNull(DeliveryOrder.build(0, listOf(listOf(1))))
    }

    @Test fun ambiguousWrongAndConflictingLinksFail() {
        assertEquals(Binder.Invalid("BIND_FORESEEN_OPTION"), bind(listOf(rule.copy(labelStart = "Choose"))))
        assertEquals(Binder.Invalid("BIND_FORESEEN_WRONG"), bind(listOf(rule.copy(impliedOptionId = "n"))))
        assertEquals(Binder.Invalid("BIND_FORESEEN_DUPLICATE"), bind(listOf(rule, rule)))
        assertEquals(Binder.Invalid("BIND_FORESEEN_MAP"), bind(sites = listOf(first, second.copy(interaction = 7))))
    }

    @Test fun alternativesCoverBothPathsButCannotGrantAtArrival() {
        val edges = listOf(listOf(1, 2), listOf(3), listOf(3), listOf(0), emptyList())
        val order = requireNotNull(DeliveryOrder.build(0, edges))
        assertTrue(order.grantedBefore(setOf(1, 2), 3))
        assertFalse(order.grantedBefore(setOf(1, 3), 3))
        assertFalse(order.grantedBefore(setOf(3), 0))
        assertFalse(order.grantedBefore(setOf(0), 4))
        assertFalse(order.grantedBefore(setOf(0, 5), 3))
    }
}
