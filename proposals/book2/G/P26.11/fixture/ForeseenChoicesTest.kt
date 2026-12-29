package studio.engine.vm

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.DeliveryOrder
import studio.script.compiler.bind.ForeseenBinding as Binder
import studio.engine.world.Pending
import studio.engine.world.World
import studio.script.model.ir.ForeseenIssue
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PackHeader
import studio.script.model.ir.ForeseenIssue.Link
import studio.script.model.ir.ForeseenIssue.Pick

internal class ForeseenChoicesTest {
    private val links = listOf(Link(Pick(7, 0), Pick(2, 1)), Link(Pick(2, 1), Pick(4, 0)))
    private val plan = ForeseenPlan(ForeseenIssue("fixture", links))
    private val first = Step(World(Pending(7)), listOf(Emit(9)), Block.NeedsChoice(7))
    private val action = Input.Choose(7, 0)
    private fun apply(w: World, input: Input.Choose): Step? {
        if (input.option !in 0..1 || input.interaction != w.pending.interaction) return null
        val next = when (input.interaction) {
            7 -> 2
            2 -> 4
            else -> null
        }
        val world = World(Pending(next), 10 * w.score + input.option + 1)
        val block = next?.let { Block.NeedsChoice(it) } ?: Block.Ended
        return Step(world, listOf(Emit(input.interaction)), block, listOf(input.interaction + 10))
    }

    private val choices = ForeseenChoices(plan, apply = ::apply)
    private val opened = choices.open(first)

    @Test fun chainIsOnePublicationAndReplayDoesNotApplyTwice() {
        val done = requireNotNull(choices.choose(opened, action))
        assertEquals(Block.Ended, done.step.block)
        assertEquals(121, done.step.world.score)
        assertEquals(listOf(7, 2, 4), done.emitted.map { it.marker })
        assertEquals(listOf(action, Input.Choose(2, 1), Input.Choose(4, 0)), done.journal.inputs)
        val replay = requireNotNull(choices.replay(first, done.journal))
        assertEquals(done.state.journal, replay.state.journal)
        assertEquals(2, replay.state.journal.filterIsInstance<ForeseenPlan.Foreseen>().size)
        assertEquals(done.step.world.score, replay.step.world.score)
        assertEquals(done.emitted, replay.emitted)
        assertEquals(listOf(17, 12, 14), done.visited)
        assertEquals(done.visited, replay.visited)
    }

    @Test fun alternatePickReturnsControlAndReplayResumesAtPrompt() {
        val saved = Journal().append(action.copy(option = 1))
        val frame = requireNotNull(choices.replay(first, saved))
        assertEquals(Block.NeedsChoice(2), frame.step.block)
        assertEquals(listOf(Emit(7)), frame.emitted)
        assertEquals(Block.NeedsChoice(4), choices.choose(frame, Input.Choose(2, 0))?.step?.block)
    }

    @Test fun truncatedChangedOrExtraAutomaticInputFails() {
        val short = Journal().append(action)
        assertNull(choices.replay(first, short))
        assertNull(choices.replay(first, short.append(Input.Choose(2, 0)).append(Input.Choose(4, 0))))
        val done = requireNotNull(choices.choose(opened, action))
        assertNull(choices.replay(first, done.journal.append(action)))
        assertNull(choices.replay(first, Journal().append(Input.Send)))
    }

    @Test fun staleOrInconsistentCursorsNeverDispatch() {
        val guard = ForeseenChoices(plan) { _, _ -> error("unexpected dispatch") }
        assertNull(guard.choose(guard.open(first), action.copy(interaction = 1)))
        assertNull(guard.choose(guard.open(first.copy(block = Block.NeedsChoice(1))), Input.Choose(1, 0)))
        assertNull(guard.choose(guard.open(first.copy(block = Block.NeedsSend)), action))
    }

    @Test fun invalidChildDoesNotCommitTheParent() {
        for (bad in listOf<Block?>(null, Block.Faulted, Block.NeedsChoice(2))) {
            val broken = ForeseenChoices(plan) { world, input ->
                if (input == action) apply(world, input) else bad?.let { Step(world, emptyList(), it) }
            }
            val start = broken.open(first)
            assertNull(broken.choose(start, action))
            assertTrue(start.journal.inputs.isEmpty())
            assertTrue(start.state.journal.isEmpty())
        }
    }

    @Test fun cycleStopsEvenIfEveryStepAllocatesANewWorld() {
        var calls = 0
        val loop = ForeseenChoices(plan) { _, _ ->
            calls++
            Step(World(Pending(2)), emptyList(), Block.NeedsChoice(2))
        }
        assertNull(loop.choose(loop.open(first), action))
        assertEquals(2, calls)
    }

    private val pack = EpisodePack { world, input ->
        when (input) {
            action -> Step(World(Pending(null), 1), listOf(Emit(7)), Block.NeedsSend)
            Input.Send -> Step(World(Pending(2), world.score + 5), listOf(Emit(8)), Block.NeedsChoice(2), listOf(18))
            is Input.Choose -> apply(world, input)
            else -> null
        }
    }
    private val mixed = requireNotNull(ForeseenChoices.bind(plan, pack))

    @Test fun onlyVerifiedMatchingDeclarationsCanBind() {
        for (hash in listOf("", " ", "other")) {
            val wrong = EpisodePack(PackHeader(hash)) { _, _ -> error("unexpected dispatch") }
            assertNull(ForeseenChoices.bind(plan, wrong))
            if (hash.isBlank()) {
                assertNull(ForeseenChoices.bind(ForeseenPlan(ForeseenIssue(hash, links)), wrong))
            }
        }
    }

    @Test fun rebindingEvenTheSamePackRequiresReplayBeforeContinuing() {
        val other = requireNotNull(ForeseenChoices.bind(plan, pack))
        val start = mixed.open(first)
        assertNull(other.choose(start, action))
        val prefix = requireNotNull(mixed.choose(start, action))
        assertNull(other.accept(prefix, Input.Send))
        val restored = requireNotNull(other.replay(first, prefix.journal))
        assertNotNull(other.accept(restored, Input.Send))
    }

    @Test fun replayAcrossSendResumesTheSameCauseAndPublishesOneBatch() {
        val prefix = requireNotNull(mixed.choose(mixed.open(first), action))
        assertEquals(Block.NeedsSend, prefix.step.block)
        val resumed = requireNotNull(mixed.replay(first, prefix.journal))
        assertNull(mixed.choose(resumed, Input.Choose(2, 1)))
        val result = requireNotNull(mixed.accept(resumed, Input.Send))
        assertEquals(listOf(action, Input.Send, Input.Choose(2, 1), Input.Choose(4, 0)), result.journal.inputs)
        assertEquals(listOf(8, 2, 4), result.emitted.map { it.marker })
        assertEquals(listOf(18, 12, 14), result.visited)
        assertEquals(621, result.step.world.score)
        val restored = requireNotNull(mixed.replay(first, result.journal))
        assertEquals(result.state.journal, restored.state.journal)
        assertEquals(result.step.world.score, restored.step.world.score)
        assertEquals(Block.Ended, restored.step.block)
        assertNull(mixed.replay(first, prefix.journal.append(Input.Send)))
        assertNull(mixed.accept(restored, Input.Send))
    }

    @Test fun rejectedSendCannotConsumeAnAnswerOrAdvanceAnotherIssue() {
        val prefix = requireNotNull(mixed.choose(mixed.open(first), action))
        val foreign = requireNotNull(ForeseenChoices.bind(ForeseenPlan(ForeseenIssue("fixture", links)),
            EpisodePack { _, _ -> error("cross-issue dispatch") }))
        assertNull(foreign.accept(prefix, Input.Send))
        assertNull(choices.accept(prefix, Input.Send))
        assertNull(mixed.accept(prefix, Input.Other))
        for (block in listOf(Block.Faulted, Block.NeedsChoice(3), Block.NeedsSend)) {
            val broken = requireNotNull(ForeseenChoices.bind(plan, EpisodePack { world, input ->
                if (input == Input.Send) Step(World(Pending(2)), emptyList(), block) else pack.reduce(world, input)
            }))
            val local = requireNotNull(broken.replay(first, prefix.journal))
            assertNull(broken.accept(local, Input.Send))
        }
        assertEquals(listOf(action), prefix.journal.inputs)
        assertEquals(1, prefix.state.journal.size)
    }

    @Test fun coldResumeRestoresSendsAndAutomaticCausesAcrossBindings() {
        val writer = requireNotNull(ForeseenChoices.bind(published, pack))
        val reader = requireNotNull(ForeseenChoices.bind(ForeseenPlan(ForeseenIssue("fixture", links, "run-1")), pack))
        val prefix = requireNotNull(writer.choose(writer.open(first), action))
        val restored = requireNotNull(reader.resume(first, requireNotNull(writer.save(prefix))))
        val end = requireNotNull(reader.accept(restored, Input.Send))
        val saved = requireNotNull(reader.save(end))
        val replayed = requireNotNull(writer.resume(first, saved))
        assertEquals(end.step.world.score, replayed.step.world.score)
        assertEquals(end.step.block, replayed.step.block)
        assertEquals(end.state.journal, replayed.state.journal)
        assertEquals(2, replayed.state.journal.filterIsInstance<ForeseenPlan.Foreseen>().size)
        assertArrayEquals(saved, writer.save(replayed))
        assertNull(writer.save(end))
        assertNull(mixed.save(mixed.open(first)))
    }

    @Test fun wrongPublicationAndPackFailBeforeAnyReducerCall() {
        val writer = requireNotNull(ForeseenChoices.bind(published, pack))
        val saved = requireNotNull(writer.save(requireNotNull(writer.choose(writer.open(first), action))))
        for ((hash, key) in listOf("fixture" to "run-2", "changed" to "run-1", "fixture" to " ")) {
            val guard = EpisodePack(PackHeader(hash)) { _, _ -> error("unexpected dispatch") }
            val reader = requireNotNull(ForeseenChoices.bind(ForeseenPlan(ForeseenIssue(hash, links, key)), guard))
            assertNull(reader.resume(first, saved))
        }
    }

    @Test fun rejectTornRecordsTrailingBytesAndForgedAutomaticCause() {
        val writer = requireNotNull(ForeseenChoices.bind(published, pack))
        val prefix = requireNotNull(writer.choose(writer.open(first), action))
        val saved = requireNotNull(writer.save(requireNotNull(writer.accept(prefix, Input.Send))))
        for (size in saved.indices) assertNull(writer.resume(first, saved.copyOf(size)))
        assertNull(writer.resume(first, saved + 0.toByte()))
        val changed = saved.copyOf()
        changed[changed.lastIndex] = 0 // actual second cause is option one
        assertNull(writer.resume(first, changed))
        val different = ForeseenPlan(ForeseenIssue("fixture", emptyList(), "run-1"))
        val unlinked = requireNotNull(ForeseenChoices.bind(different, pack))
        assertNull(unlinked.resume(first, saved))
    }

    private val published = ForeseenPlan(ForeseenIssue("fixture", links, "run-1"))

    private fun compile(id: String?, last: String = "x", reverse: Boolean = false): Binder.Result {
        val sites = listOf(7, 2, 4).mapIndexed { pc, interaction ->
            Binder.Site("site$pc", pc, interaction, listOf(Binder.Option("x", "X"), Binder.Option("y", "Y")))
        }
        val rules = listOf(
            Binder.Request("site0", "X", "site1", "y"),
            Binder.Request("site1", "Y", "site2", last),
        )
        val graph = requireNotNull(DeliveryOrder.build(0, listOf(listOf(1), listOf(2), emptyList())))
        return Binder.bind("fixture", graph, sites, if (reverse) rules.reversed() else rules, id)
    }

    @Test fun compilerOwnsPublicationAndUnpublishedPlayCannotSave() {
        for (id in listOf("", " ", "x".repeat(257))) {
            assertEquals(Binder.Invalid("BIND_FORESEEN_PUBLICATION"), compile(id))
        }
        val local = requireNotNull(ForeseenChoices.bind(ForeseenPlan((compile(null) as Binder.Bound).issue), pack))
        assertNull(local.save(requireNotNull(local.choose(local.open(first), action))))
    }

    @Test fun changedFutureRuleRejectsPrefixBeforeDispatchEvenWhenIdIsReused() {
        fun planFor(id: String, last: String, reverse: Boolean = false) =
            ForeseenPlan((compile(id, last, reverse) as Binder.Bound).issue)
        val writer = requireNotNull(ForeseenChoices.bind(planFor("one", "x"), pack))
        val prefix = requireNotNull(writer.choose(writer.open(first), action))
        val bytes = requireNotNull(writer.save(prefix))
        val guard = EpisodePack { _, _ -> error("stale prefix dispatched") }
        for (plan in listOf(planFor("one", "y"), planFor("two", "x"))) {
            assertNull(requireNotNull(ForeseenChoices.bind(plan, guard)).resume(first, bytes))
        }
        val reader = requireNotNull(ForeseenChoices.bind(planFor("one", "x", reverse = true), pack))
        val restored = requireNotNull(reader.resume(first, bytes))
        assertArrayEquals(bytes, reader.save(restored))
        assertEquals(Block.Ended, reader.accept(restored, Input.Send)?.step?.block)
    }
}
