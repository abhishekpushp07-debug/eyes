package studio.script.compiler

import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.ast.Item
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class AstBuilderTest {
    @Test
    fun everyMiniLineHasItsOwnTypedNodeAndLocation() {
        val source = AstFixture.load("titles/_fixtures/mini")
        val items = source.items
        assertEquals(MESSAGES, items.filterIsInstance<Item.Message>().size)
        assertEquals(EVENTS, items.filterIsInstance<Item.Event>().size)
        assertEquals(NOTES, items.filterIsInstance<Item.Note>().size)
        assertEquals(PINS, items.filterIsInstance<Item.Pin>().size)
        assertEquals(CHOICES, items.filterIsInstance<Item.Choice>().size)
        assertEquals(LEDGERS, items.filterIsInstance<Item.LedgerLine>().size)
        assertEquals(NOTIFICATIONS, items.filterIsInstance<Item.Notif>().size)
        assertEquals(THREADS, items.filterIsInstance<Item.ThreadSwitch>().size)
        assertEquals(BLOCKS, items.filterIsInstance<Item.BranchOpen>().size)
        assertEquals(BLOCKS, items.filterIsInstance<Item.BranchClose>().size)
        val options = items.filterIsInstance<Item.Choice>().flatMap { it.options }
        assertEquals(OPTIONS, options.size)
        assertEquals(PinId("P01"), items.filterIsInstance<Item.Pin>().first().id)
        assertEquals(FlagId("KEPT"), options.first().flags.single())
        assertEquals(FIRST_OPTION, options.first().ref.line)
        val refs = items.map { it.ref } + options.map { it.ref }
        assertEquals(refs.size, refs.distinct().size)
    }

    @Test
    fun lowercaseFlagStaysVisibleAndWarnsAtTheOption() {
        val result = AstFixture.parse(HEADER + "? Test\n- [ok] {label} => {rig} {GOOD} {M-}")
        val problems = result.problemsOrEmpty()
        assertEquals(
            listOf(ProblemCode.PARSE_OPTION, ProblemCode.PARSE_FLAG_LOOKALIKE),
            problems.map { it.code },
        )
        for (problem in problems) {
            assertEquals(Severity.WARNING, problem.severity)
            assertEquals(OPTION_LINE, problem.ref?.line)
        }
        val choice = assertNotNull(result.getOrNull()).items.filterIsInstance<Item.Choice>().single()
        val option = choice.options.single()
        assertEquals("{rig}", option.outcome)
        assertEquals(listOf(FlagId("GOOD")), option.flags)
        assertEquals(listOf("GOOD", "M-"), option.tokens)
    }

    @Test
    fun warnsForAnyBraceLeftAfterValidFlagsAreRemoved() {
        for (text in listOf("{LOCKED }", "{LOCKED, M-}", "{LOCKED", "LOCKED}")) {
            val result = AstFixture.parse(HEADER + "? Test\n- [ok] show => $text {GOOD}")
            val problem = result.problemsOrEmpty().single()
            assertEquals(ProblemCode.PARSE_FLAG_LOOKALIKE, problem.code)
            assertEquals(Severity.WARNING, problem.severity)
            assertEquals(OPTION_LINE, problem.ref?.line)
            val choice = assertNotNull(result.getOrNull()).items.filterIsInstance<Item.Choice>().single()
            assertEquals(text, choice.options.single().outcome)
            assertEquals(listOf("GOOD"), choice.options.single().tokens)
        }
    }

    @Test
    fun invalidPinReferencesCannotEnterTheTree() {
        val result = AstFixture.parse(HEADER + "+ 00 | Test | Description")
        assertNull(result.getOrNull())
        assertEquals(ProblemCode.ID_INVALID, result.problemsOrEmpty().single().code)
    }

    private companion object {
        const val HEADER = "= EP 1 | One | 1 Jan 2028 | Test\n"
        const val OPTION_LINE = 3
        const val MESSAGES = 23
        const val EVENTS = 35
        const val NOTES = 1
        const val PINS = 4
        const val CHOICES = 8
        const val OPTIONS = 18
        const val LEDGERS = 1
        const val NOTIFICATIONS = 3
        const val THREADS = 7
        const val BLOCKS = 7
        const val FIRST_OPTION = 9
    }
}
