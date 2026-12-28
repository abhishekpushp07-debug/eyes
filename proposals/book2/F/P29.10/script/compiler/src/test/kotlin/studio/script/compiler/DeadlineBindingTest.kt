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
import studio.kernel.StoryInstant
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
        val tail = listOf(guard("A", 4), end, guard("OLD-A", 7), Op.Jump(6), end)
        val none = DeadlineFields(5, "none")
        reject(bind(none, tail), "BIND_TIMEOUT_NO_PATH")
        assertNotNull(bind(none, tail, setOf(FlagId("OLD"))).getOrNull())
        assertNotNull(bind(none, tail, setOf(FlagId("A"))).getOrNull())
    }

    @Test fun waitAndContextCannotMaskAMissingBranch() {
        val none = DeadlineFields(1, "none")
        val tail = listOf(Op.Hold(1), guard("A", 5), end)
        reject(bind(none, tail), "BIND_TIMEOUT_NO_PATH")
        assertNotNull(bind(none, tail, setOf(FlagId("A"))).getOrNull())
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
}
