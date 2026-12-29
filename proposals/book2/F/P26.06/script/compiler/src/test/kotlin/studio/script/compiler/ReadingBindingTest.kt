package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.bind.ReadingBinding
import studio.script.compiler.bind.ReadingBinding.Displayed
import studio.script.compiler.bind.ReadingBinding.Input
import studio.script.compiler.bind.ReadingBinding.Item
import studio.script.model.ir.Details
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Nothing as EmptyAnswer
import studio.script.model.ir.Phrase
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

class ReadingBindingTest {
    private val file = AssetId("note")
    private val line = Target.Line(file, 1)
    private val document = Target.File(file)
    private val message = Target.Message(ThreadId("room"), "Blue tag")
    private val anchor = """message(room, 10:00, "Blue")"""
    private val items = mapOf(
        anchor to Item(message, "Blue tag", true, true),
        "line(note, 1)" to Item(line, "blue blue blue", true),
        "line(note, 2)" to Item(Target.Line(file, 2), "blue", false),
        "file(note)" to Item(document, hasPanel = true),
        "row(note, 1)" to Item(LogRowTarget(file, 1)),
    )
    private val row = Displayed("room", "Blue tag", message)
    private val binder = ReadingBinding(items::get, listOf(row))
    private fun input(option: Int, expression: String) =
        Input(option, expression, SourceRef("bindings", 5 + option), SourceRef("script", 10 + option))

    private fun reject(code: String, vararg expressions: String) {
        val inputs = expressions.mapIndexed(::input)
        val issue = binder.bind(inputs).problemsOrEmpty().single()
        assertEquals(inputs.last().binding, issue.ref)
        assertTrue(issue.message.startsWith(code), issue.message)
        assertTrue(issue.message.endsWith("script line " + inputs.last().script.line))
    }

    @Test fun explicitEmptyKeepsOptionZeroAndSkippedOptionsAbsent() {
        val result = binder.bind(listOf(input(0, "nothing()"), input(2, "details(file(note))")))
        assertEquals(mapOf(0 to listOf(EmptyAnswer), 2 to listOf(Details(document))), result.getOrNull())
        reject("BIND_NOTHING_TWICE", "nothing()", "nothing()")
    }

    @Test fun phraseUsesFullMessageAndFoldedOwnership() {
        val first = """phrase($anchor, "BLUE tag")"""
        assertEquals(Phrase(message, "BLUE tag"), binder.bind(listOf(input(0, first))).getOrNull()!![0]!!.single())
        reject("BIND_TARGET_SHARED", first, """phrase($anchor, "blue, TAG")""")
        reject("BIND_PHRASE_NOT_IN_TEXT", """phrase($anchor, "green")""")
    }

    @Test fun countsOverlapsAndChecksEveryPath() {
        reject("BIND_PHRASE_AMBIGUOUS", """phrase(line(note, 1), "blue blue")""")
        reject("BIND_PHRASE_UNREACHABLE", """phrase(line(note, 2), "blue")""")
    }

    @Test fun equalSetsCannotBeOwnedByTwoOptions() {
        val first = "set(line(note, 1), file(note))"
        assertEquals(SetOf(listOf(line, document)), binder.bind(listOf(input(0, first))).getOrNull()!![0]!!.single())
        reject("BIND_TARGET_SHARED", first, "set(file(note), line(note, 1))")
        reject("BIND_SET_TOO_SMALL", "set(file(note), file(note))")
    }

    @Test fun panelAndRowRestrictions() {
        reject("BIND_DETAILS_NO_PANEL", "details(line(note, 1))")
        reject("BIND_PHRASE_SOURCE", """phrase(row(note, 1), "blue")""")
        reject("BIND_SET_MEMBER", "set(row(note, 1), file(note))")
    }

    @Test fun repeatedDisplayCannotBeDisambiguatedByAnAnchor() {
        val result = ReadingBinding(items::get, listOf(row, row)).bind(listOf(input(0, "details($anchor)")))
        assertTrue(result.problemsOrEmpty().single().message.startsWith("BIND_MESSAGE_AMBIGUOUS"))
    }

    @Test fun systemLineRequiresUniqueDisplayedEvent() {
        val event = """event(room, "Blue")"""
        val item = Item(message, "Blue tag", systemEvent = true)
        val rows = listOf(row)
        val input = listOf(input(0, event))
        val result = ReadingBinding({ item }, rows).bind(input)
        assertEquals(message, result.getOrNull()!![0]!!.single())
        assertTrue(ReadingBinding({ item }, rows + row).bind(input).problemsOrEmpty().isNotEmpty())
        assertTrue(ReadingBinding({ item.copy(systemEvent = false) }, rows).bind(input).problemsOrEmpty().isNotEmpty())
    }
}
