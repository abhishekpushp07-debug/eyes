package studio.script.compiler

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.kernel.Outcome
import studio.kernel.PinId
import studio.kernel.SourceRef
import studio.script.compiler.ast.Item.Choice
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.CheckedChoice
import studio.script.compiler.bind.ReadingBinding
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.model.ir.Nothing as EmptyAnswer
import studio.script.model.ir.Target

class ReadingDispatchTest {
    private val tag = Target.Pin(PinId("tag"))
    private val pins = ReadingBinding.fromDirectory(emptyList(), listOf(ReadingBinding.Item(tag)))
    private val refs = List(4) { SourceRef("script", it + 1) }
    private val pinned = Choice("Select", listOf("Blue.", "Blue?", "Other", "Last").mapIndexed { i, label ->
        val inherited = if (i == 0) listOf(tag.id) else emptyList()
        Option(OptionKind.OK, inherited, OptionResult.RIGHT, label, "", emptyList(), refs[i])
    }, SourceRef("script", 20))

    private fun read(toml: String): Outcome<BindingFile> {
        val path = Files.createTempFile("reading", ".toml")
        return try {
            Files.writeString(path, toml.trimIndent())
            BindingFile.read(path)
        } finally {
            Files.deleteIfExists(path)
        }
    }

    private fun resolveTable(raw: String, inferred: String? = null) =
        pins.readChoice(read("[[choice]]\n" + raw.trimIndent()).getOrNull()!!, 0, Anchors(pinned), { inferred }) {
            error("Unexpected legacy dispatch")
        }

    @Test fun readingPreservesManualClearSpeechAndTimeoutAtZero() {
        val bound = resolveTable("""
            at = "Select"
            deadline = 15
            [[choice.option]]
            at = "Other"
            targets = ["nothing()"]
            [[choice.option]]
            at = "Blue."
            targets = []
            onTimeout = true
            [[choice.option]]
            at = "Last"
            say = true
        """).getOrNull()!!
        assertEquals(0, bound.choice.onTimeout)
        assertEquals("Last", bound.choice.options.getValue(3).say)
        assertEquals(mapOf(refs[0] to emptyList(), refs[2] to listOf(EmptyAnswer)), bound.targets)
    }

    @Test fun readingNeverInfersTimeoutFromFirstOption() {
        val row = """
            [[choice.option]]
            at = "Blue."
            targets = ["nothing()"]
        """.trimIndent()
        assertEquals(null, resolveTable("deadline = 10\n$row").getOrNull()!!.choice.onTimeout)
        assertTrue(resolveTable("$row\nonTimeout = true") is Outcome.Err)
        assertTrue(resolveTable("$row\nglyph = 'invalid'") is Outcome.Err)
    }

    @Test fun readingCannotBypassToolSpecificValidation() {
        val row = """
            [[choice.option]]
            at = "Other"
            targets = ["nothing()"]
        """.trimIndent()
        assertTrue(resolveTable(row, "compare") is Outcome.Err)
        assertTrue(resolveTable("artifact = 'pins(tag)'\n$row") is Outcome.Err)
        assertTrue(resolveTable(row, "cross") is Outcome.Err)
    }

    @Test fun ordinaryClockRetainsCheckedMetadataAndCompletedPicks() {
        val source = read("""
            [[choice]]
            tool = "clock"
            artifact = "pins(tag)"
            [[choice.option]]
            at = "Blue."
            targets = ["pin(tag)"]
        """).getOrNull()!!
        var calls = 0
        val result = pins.readChoice(source, 0, Anchors(pinned), { error("Unexpected inference") }) {
            calls++
            Outcome.Ok(CheckedChoice(it.copy(options = emptyMap()), mapOf(0 to listOf(tag), 1 to listOf(Target.Pick(1)))))
        }.getOrNull()!!
        assertEquals(1, calls)
        assertTrue(result.choice.options.isEmpty())
        assertEquals(listOf(Target.Pick(1)), result.targets.getValue(refs[1]))
    }
}
