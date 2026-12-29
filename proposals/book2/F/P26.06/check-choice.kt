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
import studio.kernel.ProblemCode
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
        ReadingBinding.readChoices(
            read("[[choice]]\n" + raw.trimIndent()).getOrNull()!!, Anchors(pinned, inferred), emptyList(),
        ) { pins }.map { it.single() }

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
            at = "Select"
            present = "tool"
            tool = "clock"
            artifact = "pins(tag)"
            [[choice.option]]
            at = "Blue."
            targets = ["pin(tag)"]
        """).getOrNull()!!
        val result = ReadingBinding.readChoices(source, Anchors(pinned), emptyList()) {
            error("Clock choice must not load reading facts")
        }.getOrNull()!!.single()
        assertEquals("true", result.choice.block["clockRows"])
        assertEquals("false", result.choice.block["clockDeduction"])
        assertEquals(listOf(tag), result.targets.getValue(refs[0]))
        for (i in 1..3) assertEquals(listOf(Target.Pick(i)), result.targets.getValue(refs[i]))
    }

    @Test fun duplicatePhysicalTablesDoNotOverwriteReadingOverrides() {
        val result = resolveTable("""
            at = "Select"
            [[choice.option]]
            at = "Other"
            targets = ["nothing()"]
            [[choice]]
            at = "Sel"
        """)
        assertEquals(ProblemCode.BIND_DUPLICATE_KEY, (result as Outcome.Err).problems.single().code)
    }

    @Test fun legacyCrossChecksTheActualQuoteAndClaimId() {
        val raw = """
            tool = "cross"
            claim = [{ id = "a", from = 'text("Select")' }]
            [[choice.option]]
            at = "Other"
            targets = ["against(a,pin(tag))"]
        """
        val valid = resolveTable(raw).getOrNull()!!
        assertTrue(valid.targets.getValue(refs[2]).single() is Target.Against)
        val absent = resolveTable(raw.replace("Select", "Missing")) as Outcome.Err
        assertEquals(ProblemCode.BIND_CLAIM_NOT_IN_SCRIPT, absent.problems.single().code)
        assertTrue(resolveTable(raw.replace("against(a", "against(b")) is Outcome.Err)
        assertTrue(resolveTable(raw.replace("against(a,pin(tag))", "nothing()")) is Outcome.Err)
    }

    @Test fun legacyTargetValidationRejectsSharedAnswersAndMissingClockPins() {
        val raw = """
            present = "tool"
            tool = "clock"
            artifact = "pins(tag)"
            [[choice.option]]
            at = "Blue."
            targets = ["pin(tag)"]
            [[choice.option]]
            at = "Other"
            targets = ["pin(tag)"]
        """
        val shared = resolveTable(raw) as Outcome.Err
        assertEquals(ProblemCode.BIND_TARGET_SHARED, shared.problems.single().code)
        val missing = resolveTable(raw.replace("pins(tag)", "pins(absent)")) as Outcome.Err
        assertEquals(ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT, missing.problems.single().code)
    }
}
