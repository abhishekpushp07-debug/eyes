package studio.script.compiler

import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test
import studio.engine.director.StageSleep
import studio.engine.director.schedule
import studio.engine.vm.OutcomeDelivery
import studio.engine.world.Cursor
import studio.engine.world.OutcomeFrame
import studio.script.compiler.bind.ProgramLocks
import studio.script.compiler.bind.programLocks
import studio.script.model.ir.OutcomePoint
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.LockBoundary
import studio.script.compiler.bind.LockStageBinding
import studio.script.compiler.bind.OutcomeExit
import studio.script.compiler.bind.resolve
import studio.script.compiler.bind.resolveLowered
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult

class ResolvedLocksTest {
    private fun ref(line: Int) = SourceRef("e6", line)
    private fun option(line: Int, text: String) =
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "label", text, emptyList(), ref(line))

    private val event = Item.Event("alpha beat", ref(176))
    private val choice = Item.Choice("pick", listOf(option(180, "left"), option(181, "right")), ref(179))
    private val items = listOf(event, choice, Item.Notif("end", ref(182)))
    private val clear = listOf(176, 180, 181).associate { ref(it) to LockBoundary.CLEAR }

    private fun resolve(
        vararg selectors: String,
        episode: List<Item> = items,
        bounds: Map<SourceRef, LockBoundary> = clear,
        exits: Map<SourceRef, Set<OutcomeExit>> = episode.filterIsInstance<Item.Choice>().flatMap { prompt ->
            prompt.options.mapIndexed { i, opt -> opt.ref to setOf(OutcomeExit(prompt.ref, i, 0, 4)) }
        }.toMap(),
        returns: Map<OutcomeExit, LockBoundary> = exits.flatMap { (ref, frames) ->
            frames.mapNotNull { frame -> bounds[ref]?.let { frame to it } }
        }.toMap(),
    ): LockStageBinding.Result<SourceRef> {
        val path = Files.createTempFile("lock", ".toml")
        try {
            Files.writeString(path, selectors.joinToString("\n") { "[[stage]]\nat = '$it'\nlock = true\nsettle = 0.1" })
            val file = requireNotNull(BindingFile.readWithStageLocks(path).getOrNull())
            return LockStageBinding.resolve(episode, file, bounds, exits, returns) {
                if (it == event.text) "narration" else "card"
            }
        } finally {
            Files.deleteIfExists(path)
        }
    }

    @Test fun selectedOutcomeOnly() {
        val result = resolve("outcome(\"rig\")")
        assertEquals(mapOf(ref(181) to 100L), result.locks)
        val sleep = StageSleep(result.locks)
        assertNull(sleep.afterItem(choice.ref))
        assertNull(sleep.afterItem(ref(180)))
        val opening = requireNotNull(sleep.afterItem(ref(181)))
        assertTrue(sleep.dark(opening, 90))
        assertFalse(sleep.wake(opening, 189))
        assertFalse(sleep.canReveal)
        assertTrue(sleep.wake(opening, 190))
    }

    @Test fun failedSecondSelectorDropsEveryLock() {
        for (bad in listOf("pick", "outcome(\"none\")", "event(\"\")", "event(\"alpha\"", "outcome(\"ri\")x")) {
            val result = resolve("event(\"alpha\")", bad)
            assertTrue(result.locks.isEmpty())
            assertEquals("BIND_ANCHOR_NOT_FOUND", result.error)
            assertEquals(5, result.at?.line)
        }
    }

    @Test fun matchBeforeClassificationAndRejectAliasedAddresses() {
        val second = Item.Event("alpha system", ref(177))
        val episode = listOf(event, second) + items.drop(1)
        assertEquals("BIND_ANCHOR_AMBIGUOUS", resolve("event(\"alpha\")", episode = episode).error)
        val alias = choice.copy(options = listOf(option(179, "bad")))
        assertEquals("BIND_ANCHOR_AMBIGUOUS", resolve("outcome(\"bad\")", episode = listOf(alias) + items).error)
        assertEquals("BIND_LOCK_KIND", resolve("event(\"alpha sys\")", episode = episode).error)
    }

    @Test fun enforcePostItemFactsAndParentBounds() {
        val target = "outcome(\"right\")"
        for (span in listOf(LockBoundary.DEADLINE, LockBoundary.REAL_TIME)) {
            assertEquals("BIND_LOCK_SPAN", resolve(target, bounds = mapOf(ref(181) to span)).error)
        }
        assertNotNull(resolve(target, bounds = emptyMap()).error)
        val tail = listOf(Item.Note("x", false, ref(182)), Item.BranchClose(ref(183)), Item.ThreadSwitch("y", ref(184)))
        assertEquals("BIND_LOCK_LAST", resolve(target, episode = listOf(choice) + tail).error)
        assertEquals("BIND_LOCK_LAST", resolve(target, bounds = mapOf(ref(181) to LockBoundary.TERMINAL)).error)
    }

    @Test fun distinctOptionsCountTowardOneEpisodeLimit() {
        val pair = arrayOf("outcome(\"l\")", "outcome(\"r\")")
        assertEquals(3, resolve("event(\"alpha\")", *pair).locks.size)
        val fourth = choice.copy(options = choice.options + option(178, "four"))
        val result = resolve("event(\"alpha\")", *pair, "outcome(\"four\")",
            episode = listOf(event, fourth, items[2]), bounds = clear + (ref(178) to LockBoundary.CLEAR))
        assertEquals("BIND_LOCK_TOO_MANY", result.error)
        assertTrue(result.locks.isEmpty())
    }

    private val direct = OutcomeExit(choice.ref, 1, 2, 4)
    private val late = direct.copy(resumePc = 9)
    private val retry = direct.copy(resumePc = 3)
    private val paths = mapOf(ref(181) to setOf(direct, late, retry))
    private val facts = paths.values.flatten().associateWith { LockBoundary.CLEAR }

    @Test fun oneUnsafeReturnRevokesTheWholeSchedule() {
        val targets = arrayOf("event(\"alpha\")", "outcome(\"rig\")")
        for (unsafe in listOf(LockBoundary.REAL_TIME, LockBoundary.DEADLINE, LockBoundary.TERMINAL)) {
            val result = resolve(*targets, exits = paths, returns = facts + (late to unsafe))
            assertEquals(if (unsafe == LockBoundary.TERMINAL) "BIND_LOCK_LAST" else "BIND_LOCK_SPAN", result.error)
            assertTrue(result.locks.isEmpty())
        }
        assertEquals(2, resolve(*targets, exits = paths, returns = facts).locks.size)
    }

    @Test fun missingRetryCannotBorrowNormalExit() {
        val result = resolve("outcome(\"rig\")", exits = paths, returns = facts - retry)
        assertEquals("BIND_LOCK_BOUNDARY", result.error)
        assertTrue(result.locks.isEmpty())
    }

    @Test fun wrongFrameDoesNotProveAnOutcome() {
        val wrong = listOf(direct.copy(option = 0), direct.copy(choice = event.ref), direct.copy(lastIndex = -1))
        for (frame in wrong) {
            val result = resolve("outcome(\"rig\")", exits = mapOf(ref(181) to setOf(frame)))
            assertEquals("BIND_LOCK_BOUNDARY", result.error)
        }
    }

    @Test fun partialInventoryCannotHideALateDeadline() {
        val partial = mapOf(ref(181) to setOf(direct, retry))
        val result = resolve("event(\"alpha\")", "outcome(\"rig\")", exits = partial,
            returns = facts + (late to LockBoundary.DEADLINE))
        assertEquals("BIND_LOCK_BOUNDARY", result.error)
        assertEquals(5, result.at?.line)
        assertTrue(result.locks.isEmpty())
    }

    @Test fun evenClearFactsMustDescribeTheSameLowering() {
        val stale = direct.copy(lastIndex = direct.lastIndex + 1)
        val result = resolve("outcome(\"rig\")", exits = paths, returns = facts + (stale to LockBoundary.CLEAR))
        assertEquals("BIND_LOCK_BOUNDARY", result.error)
    }

    private val ops = List(12) { if (it == 3) Op.Ask(0) else Op.Page(it) }
    private val body = listOf(Op.Hold(1), Op.Narrate(listOf("answer")))
    private val optionalFacts = (4..9).associate { OutcomeExit(choice.ref, 1, 1, it) to LockBoundary.CLEAR }

    private fun bind(
        returns: Map<OutcomeExit, LockBoundary>,
        program: List<Op> = ops,
        mode: Resolution = Resolution.OPTIONAL,
        result: OptionResult = OptionResult.RIGHT,
    ): LockStageBinding.Result<SourceRef> {
        return lowered(returns, program, mode, result).source
    }

    private fun lowered(
        returns: Map<OutcomeExit, LockBoundary>,
        program: List<Op> = ops,
        mode: Resolution = Resolution.OPTIONAL,
        result: OptionResult = OptionResult.RIGHT,
    ): ProgramLocks {
        val prompt = choice.copy(options = choice.options.map { it.copy(result = result) })
        val options = prompt.options.map { OptionDef(it.label, result = ChoiceResult.valueOf(result.name), outcome = body) }
        val end = if (mode == Resolution.OPTIONAL) 10 else null
        val def = InteractionDef(Presentation.CARD, null, mode, prompt.prompt, null, options, end)
        val path = Files.createTempFile("lowered", ".toml")
        try {
            Files.writeString(path, """
                [[stage]]
                at = 'event("alpha")'
                lock = true
                [[stage]]
                at = 'outcome("right")'
                lock = true
                settle = 0.125
            """.trimIndent())
            val file = requireNotNull(BindingFile.readWithStageLocks(path).getOrNull())
            return LockStageBinding.programLocks(listOf(event, prompt, items.last()), file,
                clear, program, listOf(def), returns) { "narration" }
        } finally {
            Files.deleteIfExists(path)
        }
    }

    @Test fun omittedLateStopRevokesEarlierNarration() {
        val result = bind(optionalFacts.filterKeys { it.resumePc != 9 })
        assertEquals("BIND_LOCK_BOUNDARY", result.error)
        assertEquals(4, result.at?.line)
        assertTrue(result.locks.isEmpty())
    }

    @Test fun exclusiveExpiryAndLastEmittedOp() {
        assertEquals(2, bind(optionalFacts).locks.size)
        assertEquals("BIND_LOCK_BOUNDARY", bind(optionalFacts.mapKeys { it.key.copy(lastIndex = 0) }).error)
        val stop = OutcomeExit(choice.ref, 1, 1, 9)
        assertEquals("BIND_LOCK_SPAN", bind(optionalFacts + (stop to LockBoundary.DEADLINE)).error)
        assertEquals("BIND_LOCK_BOUNDARY", bind(optionalFacts + (stop.copy(resumePc = 10) to LockBoundary.CLEAR)).error)
    }

    @Test fun staleProgramCannotBorrowFacts() {
        assertEquals("BIND_LOCK_BOUNDARY", bind(optionalFacts, ops + Op.Ask(0)).error)
        val shifted = ops.map { if (it is Op.Ask) Op.Ask(1) else it }
        assertEquals("BIND_LOCK_BOUNDARY", bind(optionalFacts, shifted).error)
    }

    @Test fun wrongRetryNeedsBothRetryAndCommitFacts() {
        fun retry(facts: Map<OutcomeExit, LockBoundary>) =
            bind(facts, mode = Resolution.RETRY, result = OptionResult.WRONG)
        val both = (3..4).associate { OutcomeExit(choice.ref, 1, 1, it) to LockBoundary.CLEAR }
        assertEquals(2, retry(both).locks.size)
        for (key in both.keys) assertEquals("BIND_LOCK_BOUNDARY", retry(both - key).error)
    }
    @Test fun lateOutcomeEndsBeforeAnotherPreviewOrComposer() {
        val delays = lowered(optionalFacts).outcomes
        assertEquals((4..9).associate { OutcomePoint(0, 1, 1, it) to 125L }, delays)
        val sleep = StageSleep(delays)
        val first = Cursor(9, OutcomeFrame(0, 1))
        val last = Cursor(9, OutcomeFrame(0, 1, 1))
        assertNull(OutcomeDelivery.completed(first, last, 1))
        val end = requireNotNull(OutcomeDelivery.completed(last, Cursor(9), 2))
        val visible = mutableListOf<String>()
        val queue = ArrayDeque<() -> Unit>()
        lateinit var opening: StageSleep.Opening
        sleep.schedule(
            listOf("hold", "answer", "preview"), listOf(end),
            event = { name -> queue.add { visible.add(name) } },
            barrier = { begin -> queue.add { opening = begin() } },
            input = { queue.add { visible.add("composer") } },
        )
        fun drain() {
            while (sleep.canReveal && queue.isNotEmpty()) queue.removeFirst()()
        }
        drain()
        assertEquals(listOf("hold", "answer"), visible)
        assertFalse(sleep.wake(opening, 500))
        assertTrue(sleep.dark(opening, 600))
        assertFalse(sleep.wake(opening, 724))
        drain()
        assertEquals(2, visible.size)
        assertTrue(sleep.wake(opening, 725))
        drain()
        assertEquals(listOf("hold", "answer", "preview", "composer"), visible)
    }

    @Test fun refusedTimelineHasNoExecutablePoints() {
        assertTrue(lowered(optionalFacts.filterKeys { it.resumePc != 9 }).outcomes.isEmpty())
        assertNull(OutcomeDelivery.completed(Cursor(9), Cursor(10), 1))
        assertNull(OutcomeDelivery.completed(Cursor(9, OutcomeFrame(0, 1, 1)), Cursor(10), 1))
    }

    @Test fun validateAllCountsBeforeEnqueuingAnything() {
        val end = OutcomeDelivery(1, OutcomePoint(0, 1, 1, 9))
        val sleep = StageSleep(lowered(optionalFacts).outcomes)
        assertThrows(IllegalArgumentException::class.java) {
            sleep.schedule(listOf("answer"), listOf(end.copy(emittedCount = 0)),
                { fail() }, { fail() }, { fail() })
        }
        for (bad in listOf(-1, 0, 1, 2)) {
            assertThrows(IllegalArgumentException::class.java) {
                sleep.schedule(listOf("answer"), listOf(end, end.copy(emittedCount = bad)),
                    { fail() }, { fail() }, { fail() })
            }
        }
    }
}
