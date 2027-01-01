package studio.script.compiler

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.kernel.FlagExpr
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.Script
import studio.script.compiler.resolve.SeasonEpisode
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.Phrase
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

    private fun resolveTable(raw: String, inferred: String? = null): Outcome<ReadingBinding.Bound> {
        val body = raw.trimIndent()
        val at = if (body.startsWith("at =")) "" else "at = 'Select'\n"
        val file = read("[[choice]]\n$at$body").getOrNull()!!
        return ReadingBinding.readChoices(file, anchors(inferred = inferred), emptyList()) { pins }.map { it.single() }
    }

    @Test fun invalidReadingPrefixPointsToItsKeyAndScriptSource() {
        for ((prefix, line) in listOf("Blue" to 20, "Oth" to 3, "Missing" to 20)) {
            val result = resolveTable("""
                [[choice.option]]
                at = "Other"
                targets = ["nothing()"]
                [[choice.option]]
                say = true
                at = "$prefix"
            """)
            val problem = result.problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_OPTION_NOT_FOUND, problem.code)
            assertEquals(8, problem.ref?.line)
            assertEquals("BIND_OPTION_NOT_FOUND at script line $line", problem.message)
        }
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

    @Test fun readingRejectsComparisonFieldsEvenWithoutAnExplicitTool() {
        val row = """
            [[choice.option]]
            at = "Blue."
            targets = ["nothing()"]
        """.trimIndent()
        val fields = listOf(
            "compare = ['before', 'after']", "form = 'overlay'", "earlier = 'before'",
            "later = 'after'", "tapOn = 'after'", "reference = 'pin(tag)'", "kinds = ['pin']",
        )
        for (field in fields) {
            val result = resolveTable("$field\n$row")
            assertTrue(result is Outcome.Err, field)
            assertEquals(ProblemCode.BIND_INVALID, result.problems.single().code)
        }
        assertEquals(listOf<Target>(EmptyAnswer), resolveTable(row).getOrNull()!!.targets[refs[0]])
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
        val result = ReadingBinding.readChoices(source, anchors(), emptyList()) {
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

    private val second = pinned.copy(
        ref = SourceRef("script", 40),
        options = pinned.options.mapIndexed { i, option -> option.copy(ref = SourceRef("script", 41 + i)) },
    )
    private val blue = Item.Message("10:00", "sender", "Blue tag", false, SourceRef("script", 25))

    private fun anchors(
        items: List<Item> = listOf(pinned),
        inferred: String? = null,
        missing: SourceRef? = null,
    ): Anchors {
        val contexts = items.filter { it.ref != missing }.associate {
            it.ref to Context.InThread(ThreadId("room"))
        }
        return Anchors(SeasonTree(contexts, inferred), SeasonEpisode(Script(items)))
    }

    private fun table(n: Int, target: String) = """
        [[choice]]
        at = "Select"
        thread = "room"
        nth = $n
        [[choice.option]]
        at = "Other"
        targets = ['$target']
    """.trimIndent()

    private val phrase = """phrase(message(room, 10:00, "Blue"), "tag")"""

    private fun episode(source: String, host: Anchors) = ReadingBinding.readEpisode(
        read(source).getOrNull()!!, host, emptyList(), emptySet(),
    ) { listOf(ReadingBinding.Item(tag)) }

    @Test fun reversedIdenticalQuestionsKeepPhysicalOverrides() {
        val host = anchors(listOf(pinned, blue, second))
        val rows = table(2, phrase) + "\n" + table(1, "nothing()")
        val choices = episode(rows, host).getOrNull()!!
        assertEquals(listOf(second.ref, pinned.ref), choices.map { it.choice.item.ref })
        val expected = Phrase(Target.Message(ThreadId("room"), "blue tag"), "tag")
        assertEquals(mapOf(second.options[2].ref to listOf(expected)), choices.first().targets)
        assertEquals(mapOf(refs[2] to listOf(EmptyAnswer)), choices.last().targets)
        val invalid = episode(rows.replace("nothing()", phrase), host) as Outcome.Err
        assertTrue(invalid.problems.single().message.startsWith("BIND_PHRASE_UNREACHABLE"))
    }

    @Test fun branchScopeIsRecomputedForEachMatchedPrompt() {
        val start = Item.BranchOpen(FlagExpr.parse("FLAG").getOrNull()!!, "", SourceRef("script", 10))
        val end = Item.BranchClose(SourceRef("script", 30))
        val host = anchors(listOf(start, blue, pinned, end, second))
        assertTrue(episode(table(1, phrase), host) is Outcome.Ok)
        val result = episode(table(1, phrase) + "\n" + table(2, phrase), host) as Outcome.Err
        assertTrue(result.problems.single().message.startsWith("BIND_PHRASE_UNREACHABLE"))
    }

    @Test fun missingContextAndAmbiguousAnchorStopTheBatch() {
        val items = listOf(pinned, blue, second)
        val row = table(2, phrase)
        val missing = episode(row, anchors(items, missing = blue.ref)) as Outcome.Err
        assertEquals(blue.ref, missing.problems.single().ref)
        val result = episode(row.replace("nth = 2", ""), anchors(items)) as Outcome.Err
        assertEquals(ProblemCode.BIND_ANCHOR_AMBIGUOUS, result.problems.single().code)
    }

    @Test fun staleDirectoryPinCannotEscapeThroughASetOrMixedRow() {
        val file = ReadingBinding.Item(Target.File(studio.kernel.AssetId("note")))
        val stale = ReadingBinding.Item(Target.Pin(PinId("removed")))
        for (expression in listOf("set(file(note), pin(removed))", "pin(removed)")) {
            val rows = table(1, "nothing()") + "\n" + table(2, expression)
                .replace("targets = [", "targets = [\n    'details(file(note))',\n    ")
            val host = anchors(listOf(pinned, second))
            val result = ReadingBinding.readEpisode(read(rows).getOrNull()!!, host, emptyList(), emptySet()) {
                listOf(file.copy(hasPanel = true), stale)
            }
            val issue = result.problemsOrEmpty().single()
            assertEquals(16, issue.ref?.line)
            assertEquals("BIND_READING_ITEM at script line 43", issue.message)
        }
    }

    @Test fun resolvedSetPinMustMatchItsSpellingAndSeason() {
        val note = Target.File(studio.kernel.AssetId("note"))
        val host = anchors(listOf(pinned, second))
        val file = read(table(1, "set(file(note), pin( tag ))").replace("Other", "Blue.")).getOrNull()!!
        fun checkPin(pin: Target.Pin) = ReadingBinding.readChoices(file, host, emptyList()) {
            ReadingBinding({ raw -> ReadingBinding.Item(if (raw == "file(note)") note else pin) })
        }
        val targets = checkPin(tag).getOrNull()!!.single().targets.getValue(refs.first())
        assertEquals(listOf(studio.script.model.ir.SetOf(setOf(note, tag))), targets)
        val wrong = checkPin(Target.Pin(PinId("removed")))
        assertEquals("BIND_READING_ITEM at script line 1", wrong.problemsOrEmpty().single().message)
    }
}
