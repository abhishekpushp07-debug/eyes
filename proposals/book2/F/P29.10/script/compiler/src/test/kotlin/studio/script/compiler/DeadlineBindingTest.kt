package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.resolve.TimeResolver
import studio.script.compiler.sem.EventDef
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.OpContext
import studio.script.compiler.bind.ContinuationState
import studio.script.compiler.bind.DeadlineBinding
import studio.script.compiler.bind.DeadlineFields
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

internal class DeadlineBindingTest {
    private val ref = SourceRef("fixture", 45)
    private val now = StoryInstant(1780)
    private val fields = DeadlineFields("06:00", "Exit")
    private val options = listOf(
        OptionDef("Send one", flags = listOf(FlagId("A"))),
        OptionDef("Send two", result = ChoiceResult.WRONG),
        OptionDef("Exit"),
    )
    private val end = Op.Lock("End", true)
    private fun guard(expr: String, to: Int) = Op.JumpUnless(assertNotNull(FlagExpr.parse(expr).getOrNull()), to)
    private fun bind(
        input: DeadlineFields = fields,
        tail: List<Op> = listOf(end),
        flags: Set<FlagId> = emptySet(),
        mode: Resolution = Resolution.COMMIT,
        pc: Int = 1,
    ): Outcome<DeadlineBinding> {
        val choice = InteractionDef(Presentation.REPLY, null, mode, "Choose", null, options)
        return DeadlineBinding.bind(input, ref, listOf(Op.Hold(1), Op.Ask(0)) + tail, pc, listOf(choice),
            now, now + 20L, flags)
    }

    private fun reject(result: Outcome<DeadlineBinding>, code: String = "BIND_DEADLINE_INVALID") {
        val problem = assertIs<Outcome.Err>(result).problems.single()
        assertEquals(ref, problem.ref)
        assertEquals(code, problem.message)
    }

    @Test fun storyClockKeepsDayAndOptionalOverride() {
        assertEquals(DeadlineBinding(now + 20L, null, 2), bind().getOrNull())
        assertEquals(DeadlineBinding(now + 20L, 7, 2), bind(fields.copy(seconds = 7)).getOrNull())
    }

    @Test fun timeBoundsAndRetry() {
        for (time in listOf("05:40", "05:39")) reject(bind(fields.copy(deadline = time)), "BIND_DEADLINE_PAST")
        reject(bind(fields.copy(deadline = "06:01")), "BIND_DEADLINE_LATE")
        reject(bind(mode = Resolution.RETRY), "BIND_DEADLINE_RETRY")
    }

    @Test fun prefixAndWrongOption() {
        for (prefix in listOf("Send", "Unknown")) reject(bind(DeadlineFields(5, prefix)), "BIND_TIMEOUT_OPTION")
        reject(bind(DeadlineFields(5, "Send two")), "BIND_TIMEOUT_WRONG")
        assertEquals(1, bind(DeadlineFields(5, "Send two", allowWrongTimeout = true)).getOrNull()?.optionIndex)
    }

    @Test fun noSelectionIsDistinctFromFirstOption() {
        assertEquals(DeadlineBinding(null, 5, 0), bind(DeadlineFields(5, "Send one")).getOrNull())
        assertNull(assertNotNull(bind(DeadlineFields(5, "none")).getOrNull()).optionIndex)
    }

    @Test fun followsOnlyReachableBranchesAndPreservesPriorFlags() {
        val tail = listOf(guard("A", 4), end, guard("OLD-A", 7), Op.Jump(6), end, Op.Hold(1))
        val none = DeadlineFields(5, "none")
        reject(bind(none, tail), "BIND_TIMEOUT_NO_PATH")
        assertNotNull(bind(none, tail, setOf(FlagId("OLD"))).getOrNull())
        assertNotNull(bind(none, tail, setOf(FlagId("A"))).getOrNull())
    }

    @Test fun waitAndContextCannotMaskAMissingBranch() {
        val none = DeadlineFields(1, "none")
        val tail = listOf(Op.Hold(1), guard("A", 5), end, Op.Hold(1))
        reject(bind(none, tail), "BIND_TIMEOUT_NO_PATH")
        assertNotNull(bind(none, tail, setOf(FlagId("A"))).getOrNull())
    }

    @Test fun evenAnUntakenJumpMustHaveAValidTarget() {
        val none = DeadlineFields(5, "none")
        val flags = setOf(FlagId("A"))
        // The VM checks the target at pc 2 before falling through to the lock at pc 3.
        for (target in listOf(1, 2, 4)) {
            reject(bind(none, listOf(guard("A", target), end), flags), "BIND_TIMEOUT_NO_PATH")
        }
        assertNotNull(bind(none, listOf(guard("A", 3), end), flags).getOrNull())
    }

    @Test fun passingCannotContinueIntoAMissingInteraction() {
        val pass = fields.copy(onTimeout = "none")
        for (index in listOf(-1, 1, Int.MAX_VALUE)) {
            val branch = listOf(guard("A", 4), end, Op.Hold(1), Op.Ask(index))
            reject(bind(pass, branch), "BIND_TIMEOUT_NO_PATH")
            assertIs<Outcome.Ok<*>>(bind(pass, branch, setOf(FlagId("A"))))
        }
        val next = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Next", null, options)
        val program = listOf(Op.Ask(0), Op.Ask(1))
        val result = DeadlineBinding.bind(pass, ref, program, 0, listOf(next, next), now, null, emptySet())
        assertIs<Outcome.Ok<*>>(result)
    }

    @Test fun deadEndsLoopsAndInvalidTargets() {
        for (tail in listOf(emptyList(), listOf(Op.Jump(2)), listOf(Op.Jump(-1)), listOf(Op.Jump(30)))) {
            reject(bind(DeadlineFields(1, "none"), tail), "BIND_TIMEOUT_NO_PATH")
        }
        reject(bind(pc = 0))
        reject(bind(pc = -1))
    }

    @Test fun malformedTimesAndConflictingOverrides() {
        for (raw in listOf("6:00", "06.00", "24:00", "06:60", "8", 0, -1, 1.5, true, null)) {
            reject(bind(fields.copy(deadline = raw)))
        }
        reject(bind(DeadlineFields(8, "Exit", 4)))
        reject(bind(fields.copy(seconds = 0)))
    }

    private val prompt = Item.Choice("Pick", options.mapIndexed { index, option ->
        val result = OptionResult.valueOf(option.result.name)
        val kind = if (result == OptionResult.WRONG) OptionKind.X else OptionKind.OK
        Option(kind, emptyList(), result, option.label, "", emptyList(), ref.copy(line = index + 51))
    }, ref)
    private val intro = Item.Message("05:40", "A", "Start", false, ref.copy(line = 44))
    private val close = Item.Notif("06:00 · End", ref.copy(line = 50))
    private val ops = listOf(Op.Enter(OpContext.InScene), Op.Ask(0), end)
    private val sources = listOf(ref, ref, close.ref)

    private fun resolved(
        items: List<Item>,
        input: DeadlineFields = fields,
        refs: List<SourceRef> = sources,
        program: List<Op> = ops,
        omit: SourceRef? = null,
    ): Outcome<DeadlineBinding> {
        val episode = EpisodeAst(1, "", StoryDate(1970, 1, 2), "", items)
        val classify = { text: String ->
            if (text == "call") EventDef(EventKinds.CALL_MISSED, mapOf("at" to "05:59"), null) else null
        }
        val times = assertNotNull(TimeResolver.resolve(episode, classify).getOrNull())
        val choice = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Pick", null, options)
        return DeadlineBinding.bindResolved(input, ref, episode, times.filterKeys { it != omit }, classify,
            program, refs, listOf(choice), emptySet())
    }

    @Test fun inheritedTimesAndBranchClocksAreNotMainLineBounds() {
        val items = listOf(intro, prompt, Item.Note("note", false, ref.copy(line = 46)),
            Item.BranchOpen(assertNotNull(FlagExpr.parse("A").getOrNull()), "", ref.copy(line = 47)),
            intro.copy(time = "05:41", ref = ref.copy(line = 48)), Item.BranchClose(ref.copy(line = 49)), close)
        assertEquals(DeadlineBinding(now + 20L, null, 2), resolved(items).getOrNull())
        reject(resolved(items, fields.copy(deadline = "06:01")), "BIND_DEADLINE_LATE")
    }

    @Test fun classifiedClockCountsButArchiveDateDoesNot() {
        val items = listOf(intro, prompt, intro.copy(time = "1 Jan 1970", ref = ref.copy(line = 46)))
        assertNotNull(resolved(items).getOrNull())
        reject(resolved(items + Item.Event("call", ref.copy(line = 47))), "BIND_DEADLINE_LATE")
    }

    @Test fun staleLoweringCannotSelectAnOptionNowMarkedWrong() {
        val last = prompt.options.last().copy(kind = OptionKind.X, result = OptionResult.WRONG)
        val changed = prompt.copy(options = prompt.options.dropLast(1) + last)
        reject(resolved(listOf(intro, changed, close)))
        assertEquals(2, resolved(listOf(intro, prompt, close)).getOrNull()?.optionIndex)
    }

    @Test fun staleQuestionOrReorderedLabelsCannotReuseAnAsk() {
        for (changed in listOf(
            prompt.copy(prompt = "Other"),
            prompt.copy(options = prompt.options.reversed()),
            prompt.copy(options = prompt.options.dropLast(1)),
        )) {
            reject(resolved(listOf(intro, changed, close)))
        }
    }

    @Test fun missingTimesOrAmbiguousAskCannotDisableValidation() {
        val items = listOf(intro, prompt, close)
        reject(resolved(items, omit = ref))
        reject(resolved(items, omit = close.ref))
        reject(resolved(items, refs = sources.drop(1)))
        reject(resolved(items, program = listOf(Op.Ask(0), Op.Ask(0), end)))
        reject(resolved(items + prompt))
        reject(resolved(items + Item.BranchClose(ref.copy(line = 51))))
    }

    private fun passing(state: ContinuationState, vararg tail: Op): Outcome<DeadlineBinding> {
        val choice = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Choose", null, options)
        return DeadlineBinding.bind(
            DeadlineFields(5, "none"), ref, listOf(Op.Ask(0)) + tail, 0, listOf(choice, choice),
            now, null, emptySet(), state,
        )
    }

    @Test fun anUnopenedPageRequiresAnEntryOnTheReachableArm() {
        val state = ContinuationState(1)
        for (page in listOf(-1, 1, Int.MAX_VALUE)) {
            reject(passing(state, Op.Page(page), end), "BIND_TIMEOUT_NO_PATH")
            assertNotNull(passing(state, guard("A", 3), Op.Page(page), end).getOrNull())
        }
        assertNotNull(passing(state, Op.Page(0)).getOrNull())
    }

    @Test fun completedPagesAndAttemptedQuestionsAreTransparent() {
        val state = ContinuationState(1, setOf(0), setOf(1))
        reject(passing(state, Op.Page(0), Op.Ask(1), Op.Hold(1)), "BIND_TIMEOUT_NO_PATH")
        assertNotNull(passing(state, Op.Page(0), Op.Ask(1), end).getOrNull())
        assertNotNull(passing(state.copy(attemptedInteractions = emptySet()), Op.Page(0), Op.Ask(1)).getOrNull())
        reject(passing(state.copy(attemptedInteractions = setOf(2)), Op.Ask(2)), "BIND_TIMEOUT_NO_PATH")
    }

    @Test fun optionalQuestionDoesNotHideMissingPage() {
        val first = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Choose", null, options)
        val optional = InteractionDef(Presentation.REPLY, null, Resolution.OPTIONAL, "Extra", null, options)
        fun after(next: Op) = DeadlineBinding.bind(
            DeadlineFields(5, "none"), ref, listOf(Op.Ask(0), Op.Ask(1), next), 0,
            listOf(first, optional), now, null, emptySet(),
        )
        reject(after(Op.Page(0)), "BIND_TIMEOUT_NO_PATH")
        assertNotNull(after(end).getOrNull())
    }

    @Test fun repeatedQuestionAlreadyHasAnAttemptAtTimeout() {
        reject(passing(ContinuationState(0), Op.Ask(0)), "BIND_TIMEOUT_NO_PATH")
        assertNotNull(passing(ContinuationState(0), Op.Ask(0), end).getOrNull())
    }

    @Test fun nonEndingLockRequiresAFollowingPath() {
        val pause = Op.Lock("Pause", false)
        reject(passing(ContinuationState(0), pause), "BIND_TIMEOUT_NO_PATH")
        assertNotNull(passing(ContinuationState(0), pause, end).getOrNull())
    }
}
