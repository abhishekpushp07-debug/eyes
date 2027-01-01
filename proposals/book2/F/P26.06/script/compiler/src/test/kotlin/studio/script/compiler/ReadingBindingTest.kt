package studio.script.compiler

import java.nio.file.Files
import studio.script.compiler.bind.BindingFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.kernel.PinId
import studio.kernel.AppId
import studio.kernel.FlagExpr
import studio.script.compiler.ast.Item as AstItem
import studio.kernel.ProblemCode
import studio.script.compiler.ast.Item.Choice
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.bind.ReadingBinding.Override
import studio.kernel.AssetId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.kernel.StoryClock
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

    private val entry = ReadingBinding.Entry(ThreadId("room"), "Blue tag", StoryClock(600), beforeOnEveryPath = true)
    private val timeline = ReadingBinding.fromTimeline(listOf(entry), items::get)
    private val refs = List(4) { SourceRef("script", it + 1) }
    private fun option(index: Int, vararg targets: String) =
        ReadingBinding.Option(index, targets.toList(), SourceRef("bindings", index + 5))

    private fun ReadingBinding.accepts(raw: String) = bind(listOf(input(0, raw))).getOrNull() != null

    @Test fun resolvesClockAndLiteralPrefixBeforeFolding() {
        val phrase = """phrase(message(room, 10.00, "Blu"), "TAG")"""
        val bound = timeline.bind(listOf(input(0, phrase))).getOrNull()!!
        assertEquals(Phrase(Target.Message(entry.thread, "blue tag"), "TAG"), bound.getValue(0).single())
        for (bad in listOf("10:01", "24:00", "10:70")) assertTrue(!timeline.accepts(phrase.replace("10.00", bad)))
        assertTrue(!timeline.accepts(phrase.replace("Blu", "blu")))
    }

    @Test fun ambiguousPrefixAndFoldedCollisionAreSeparate() {
        val rows = mutableListOf(entry, entry.copy(text = "Blue dot", clock = StoryClock(601)))
        val indexed = ReadingBinding.fromTimeline(rows, items::get)
        rows.clear()
        val phrase = """phrase($anchor, "tag")"""
        assertTrue(indexed.accepts(phrase))
        assertTrue(!indexed.accepts(phrase.replace("10:00, ", "")))
        val collision = entry.copy(text = "BLUE TAG!", clock = StoryClock(601), systemEvent = true)
        val issue = ReadingBinding.fromTimeline(listOf(entry, collision), items::get)
            .bind(listOf(input(0, phrase))).problemsOrEmpty().single()
        assertTrue(issue.message.startsWith("BIND_MESSAGE_AMBIGUOUS"))
    }

    @Test fun systemPrefixCannotStandInForAMessage() {
        val event = """event(room, "Blue")"""
        val events = ReadingBinding.fromTimeline(listOf(entry.copy(systemEvent = true)), items::get)
        assertTrue(events.accepts(event))
        assertTrue(!events.accepts("""phrase($anchor, "tag")"""))
        assertTrue(!timeline.accepts(event))
        assertTrue(!events.accepts("set($event, file(note))"))
    }

    @Test fun emptyOverrideSuppressesFallbackAndMissingOverrideStaysAbsent() {
        val options = listOf(option(0), option(2, "nothing()", "details(file(note))", "nothing()"))
        val result = timeline.bindChoice(options, refs, "other", "cross")
        assertEquals(mapOf(0 to emptyList(), 2 to listOf(EmptyAnswer, Details(document))), result.getOrNull())
        for (invalid in listOf(option(0), option(4))) {
            val error = timeline.bindChoice(options + invalid, refs, null, null).problemsOrEmpty().single()
            assertEquals(invalid.binding, error.ref)
        }
    }

    @Test fun crossChecksEverySecondaryTargetAndToolDefault() {
        val pair = "set(file(note), line(note, 1))"
        val options = listOf(option(2, pair, "details(file(note))"), option(0, "nothing()"))
        val issue = timeline.bindChoice(options, refs, null, "cross").problemsOrEmpty().single()
        assertTrue(issue.message.startsWith("BIND_CROSS_MIXED"))
        assertEquals(options.first().binding, issue.ref)
        assertTrue(issue.message.endsWith("script line 3"))
        val valid = listOf(option(0, pair), option(2, "nothing()"))
        assertEquals(setOf(0, 2), timeline.bindChoice(valid, refs, "cross", null).getOrNull()!!.keys)
    }

    private val choice = Choice("Select", listOf("Blue.", "Blue?", "Other", "Last").mapIndexed { i, label ->
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, label, "", emptyList(), refs[i])
    }, SourceRef("script", 20))
    private val binding = SourceRef("bindings", 31)

    @Test fun literalPrefixesKeepOriginalOrderAndOmissions() {
        val rows = listOf(Override("Las", emptyList(), binding), Override("Blue?", null, binding),
            Override("Blue.", listOf("nothing()"), binding))
        val result = timeline.bindChoice(choice, rows, null, null)
        assertEquals(mapOf(0 to listOf(EmptyAnswer), 3 to emptyList()), result.getOrNull())
    }

    @Test fun ambiguousAndRepeatedPrefixesDoNotShiftAnswers() {
        val first = Override("Blue?", null, binding)
        for (prefix in listOf("Blue", "blue.", " ", "", "Blue?")) {
            val rows = listOf(first, Override(prefix, listOf("nothing()"), binding.copy(line = 32)))
            val issue = timeline.bindChoice(choice, rows, null, null).problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_OPTION_NOT_FOUND, issue.code)
            assertEquals(rows.last().binding, issue.ref)
            assertTrue(issue.message.endsWith(if (prefix == "Blue?") "script line 2" else "script line 20"))
        }
    }

    @Test fun directoryFactsUseKindAndPhysicalLine() {
        val facts = mutableListOf(Item(line, "Blue tag", true), Item(document, hasPanel = true),
            Item(Target.App(AppId("note")), hasPanel = false))
        val indexed = ReadingBinding.fromDirectory(listOf(entry), facts)
        facts.clear()
        assertTrue(indexed.accepts("set(file(note), line(note,1))"))
        assertTrue(indexed.accepts("""phrase(line(note, 1), "tag")"""))
        assertTrue(indexed.accepts("details(file(note))"))
        for (key in listOf("app(note)", "file(note,1)", "file(other)", "line(note)", "row(note,1)")) {
            assertTrue(!indexed.accepts("details($key)"))
        }
        for (number in listOf("0", "-1", "2", "4294967297")) {
            assertTrue(!indexed.accepts("""phrase(line(note,$number), "Blue")"""))
        }
    }

    @Test fun ambiguousFactsFailWithPhysicalOptionLine() {
        val fact = Item(document, hasPanel = true)
        val indexed = ReadingBinding.fromDirectory(emptyList(), listOf(fact, fact.copy(hasPanel = false)))
        val rows = listOf(Override("Last", listOf("details(file(note))"), binding))
        val issue = indexed.bindChoice(choice, rows, null, null).problemsOrEmpty().single()
        assertEquals(binding, issue.ref)
        assertEquals("BIND_READING_ITEM at script line 4", issue.message)
    }

    private val source = AstItem.Message("10:00", "sender", "Blue tag", false, refs[0])
    private val start = AstItem.BranchOpen(FlagExpr.parse("FLAG").getOrNull()!!, "", refs[1])
    private val end = AstItem.BranchClose(refs[2])
    private val context = ReadingBinding.Context(ThreadId("room"))
    private val phraseRow = Override("Blue.", listOf("""phrase($anchor, "tag")"""), binding)

    private fun at(vararg items: AstItem) = ReadingBinding.bindAt(
        items.toList(), items.indexOf(choice), items.indices.associateWith { context },
        emptyList(), listOf(phraseRow), null, null,
    )

    @Test fun unconditionalAndEnclosingMessagesPrecedeNestedQuestions() {
        val expected = at(source, choice).getOrNull()!!
        assertEquals(setOf(0), expected.keys)
        assertEquals(expected, at(source, start, choice, end).getOrNull())
        assertEquals(expected, at(start, source, start, choice, end, end).getOrNull())
        assertEquals(expected, at(start, source, start, end, choice, end).getOrNull())
    }

    @Test fun skippedInnerBranchesAndFutureMessagesCannotSupplyAPhrase() {
        for (result in listOf(
            at(start, source, end, choice), at(start, start, source, end, choice, end),
            at(start, source, end, start, choice, end), at(choice, source),
        )) {
            val issue = result.problemsOrEmpty().single()
            assertEquals(binding, issue.ref)
            assertEquals("BIND_PHRASE_UNREACHABLE at script line 1", issue.message)
        }
    }

    @Test fun futureSystemLinesStillParticipateInCollisionChecks() {
        val event = AstItem.Event("BLUE TAG!", refs[2])
        val issue = at(source, choice, event).problemsOrEmpty().single()
        assertTrue(issue.message.startsWith("BIND_MESSAGE_AMBIGUOUS"))
        val contexts = mapOf(0 to context, 2 to ReadingBinding.Context(ThreadId("other")))
        val result = ReadingBinding.bindAt(listOf(source, choice, event), 1, contexts, emptyList(),
            listOf(phraseRow), null, null)
        assertEquals(at(source, choice).getOrNull()!!, result.getOrNull())
    }

    @Test fun incompleteContextOrMalformedStructureCannotProduceAnswers() {
        val items = listOf(source, choice)
        val missing = ReadingBinding.bindAt(items, 1, emptyMap(), emptyList(), listOf(phraseRow), null, null)
        assertEquals(source.ref, missing.problemsOrEmpty().single().ref)
        for (result in listOf(at(source), at(start, source, choice), at(source, choice, end),
            at(source.copy(time = "25:00"), choice))) {
            assertEquals(ProblemCode.BIND_INVALID, result.problemsOrEmpty().single().code)
        }
    }

    private fun read(toml: String): studio.kernel.Outcome<BindingFile> {
        val dir = Files.createTempDirectory("reading")
        val path = dir.resolve(binding.file)
        return try {
            Files.writeString(path, toml.trimIndent())
            BindingFile.read(path)
        } finally {
            Files.deleteIfExists(path)
            Files.deleteIfExists(dir)
        }
    }

    private fun decoded(options: String): List<Override> {
        val file = read("[[choice]]\n" + options.trimIndent()).getOrNull()!!
        return ReadingBinding.decode(file).single()
    }

    @Test fun positionsSurviveFileRemovalAndEmptyChoices() {
        val file = read("""
            [[choice]]
            [[choice.option]]
            at = "Other"
            targets = ["nothing()"]
            [[choice]]
            [[choice]]
            [[choice.option]]
            at = "Last"
            targets = [
                "details()"
            ]
        """).getOrNull()!!
        val tables = ReadingBinding.decode(file)
        assertEquals(listOf(1, 0, 1), tables.map { it.size })
        assertEquals(binding.copy(line = 4), tables.first().single().binding)
        assertEquals(binding.copy(line = 8), tables.last().single().atRef)
        assertEquals(listOf(binding.copy(line = 10)), tables.last().single().targetRefs)
    }

    @Test fun blankOptionAnchorReportsItsOwnFieldAcrossChoices() {
        val result = read("""
            [[choice]]
            [[choice.option]]
            at = "Last"
            [[choice]]
            [[choice.option]]
            at = "Other"
            [[choice.option]]
            targets = ["nothing()"]
            at = " "
        """)
        val problem = result.problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_INVALID, problem.code)
        assertEquals(binding.copy(line = 9), problem.ref)
    }

    @Test fun absentPrefixCannotIdentifyEvenASingleOption() {
        val single = choice.copy(options = choice.options.take(1))
        val rows = decoded("""
            [[choice.option]]
            targets = ["nothing()"]
        """)
        val issue = timeline.bindChoice(single, rows, null, null).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_OPTION_NOT_FOUND, issue.code)
        assertEquals(binding.copy(line = 2), issue.ref)
        assertTrue(issue.message.endsWith("script line 20"), issue.message)
    }

    @Test fun invalidSiblingPreventsPartialDecoding() {
        for (bad in listOf("targets = [12]", "target = []", "onTimeout = 1")) {
            val result = read("[[choice]]\n[[choice.option]]\nat = 'Last'\n[[choice]]\n[[choice.option]]\n$bad")
            assertTrue(result is studio.kernel.Outcome.Err)
            assertTrue(result.problems.isNotEmpty() && result.problems.all { it.code == ProblemCode.BIND_INVALID })
        }
    }

    @Test fun typedTargetsPreserveFallbackClearAndDeliberateEmptyAtZero() {
        val rows = decoded("""
            [[choice.option]]
            at = "Other"
            say = false
            [[choice.option]]
            at = "Last"
            targets = []
            [[choice.option]]
            at = "Blue."
            targets = ["nothing()"]
        """)
        val result = timeline.bindChoice(choice, rows, null, null)
        assertEquals(mapOf(0 to listOf(EmptyAnswer), 3 to emptyList()), result.getOrNull())
    }

    @Test fun invalidPrefixUsesAtLineEvenWhenTargetsExist() {
        val rows = decoded("""
            [[choice.option]]
            at = "Blue"
            targets = []
        """)
        val issue = timeline.bindChoice(choice, rows, null, null).problemsOrEmpty().single()
        assertEquals(binding.copy(line = 3), issue.ref)
        assertEquals(ProblemCode.BIND_OPTION_NOT_FOUND, issue.code)
    }

    @Test fun duplicateUsesSecondTargetLineAndPhysicalScriptLine() {
        val rows = decoded("""
            [[choice.option]]
            at = "Last"
            targets = ["nothing()"]
            [[choice.option]]
            at = "Blue."
            targets = ["nothing()"]
        """)
        val issue = timeline.bindChoice(choice, rows, null, null).problemsOrEmpty().single()
        assertEquals(binding.copy(line = 7), issue.ref)
        assertEquals("BIND_NOTHING_TWICE at script line 1", issue.message)
    }

    @Test fun multilineArrayPointsToFailingExpression() {
        val rows = decoded("""
            [[choice.option]]
            at = "Last"
            targets = [
                "nothing()",
                "details()"
            ]
        """)
        val issue = timeline.bindChoice(choice, rows, null, null).problemsOrEmpty().single()
        assertEquals(binding.copy(line = 6), issue.ref)
        assertEquals("BIND_READING_SYNTAX at script line 4", issue.message)
    }

    @Test fun directAndWrappedTargetsKeepTheirIdentityAcrossDecoding() {
        val rows = decoded("""
            [[choice.option]]
            at = "Other"
            targets = ['file(note)', 'details(file(note))', 'line(note, 1)', 'app(note)', 'pin(tag)']
            [[choice.option]]
            at = "Blue."
            targets = ['$anchor', 'phrase($anchor, "tag")']
        """)
        val pin = Target.Pin(PinId("tag"))
        val app = Target.App(AppId("note"))
        val facts = listOf(Item(document, hasPanel = true), Item(line), Item(app), Item(pin))
        val result = ReadingBinding.bindAt(listOf(source, choice), 1, mapOf(0 to context), facts, rows, null, null)
        val id = Target.Message(entry.thread, "blue tag")
        assertEquals(mapOf(
            2 to listOf(document, Details(document), line, app, pin),
            0 to listOf(id, Phrase(id, "tag")),
        ), result.getOrNull())
    }

    @Test fun mixedOwnershipUsesResolvedIdentityAndSecondLocation() {
        val rows = decoded("""
            [[choice.option]]
            at = "Last"
            targets = ['details(file(note))', 'message(room, "Blu")']
            [[choice.option]]
            at = "Blue."
            targets = ['$anchor']
        """)
        val problem = timeline.bindChoice(choice, rows, null, null).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_TARGET_SHARED, problem.code)
        assertEquals(binding.copy(line = 7), problem.ref)
        assertEquals("BIND_TARGET_SHARED at script line 1", problem.message)
        val mixed = listOf(option(0, "nothing()"), option(1, "file(note)"))
        val error = timeline.bindChoice(mixed, refs, "cross", null).problemsOrEmpty().single()
        assertTrue(error.message.startsWith("BIND_CROSS_MIXED"))
    }

    @Test fun directAnchorsRejectAmbiguousWrongKindAndHeldRows() {
        val collision = ReadingBinding.fromTimeline(listOf(entry, entry.copy(text = "BLUE TAG"))) { null }
        assertTrue(!collision.accepts(anchor))
        val repeated = ReadingBinding.fromDirectory(emptyList(), listOf(Item(line), Item(line)))
        assertTrue(!repeated.accepts("line(note,1)"))
        assertTrue(!ReadingBinding({ Item(line) }).accepts("file(note)"))
        assertTrue(!ReadingBinding({ Item(LogRowTarget(file, 1)) }).accepts("line(note,1)"))
        assertTrue(!binder.accepts("row(note, 1)"))
    }

    private val tag = Target.Pin(PinId("tag"))
    private val pins = ReadingBinding.fromDirectory(emptyList(), listOf(Item(tag)))
    private val pinned = choice.copy(options = choice.options.mapIndexed { i, option ->
        if (i == 0) option.copy(pins = listOf(tag.id)) else option
    })

    @Test fun speechOnlyAndOmittedRowsRetainPinOwnership() {
        val line = SourceRef("bindings", 40)
        val direct = Override("Other", listOf("pin(tag)"), binding, targetRefs = listOf(line))
        val speech = Override("Blue.", null, binding)
        for (rows in listOf(listOf(direct), listOf(speech, direct), listOf(direct, speech))) {
            val error = pins.bySource(pinned, rows, null, null).problemsOrEmpty().single()
            assertEquals(ProblemCode.BIND_TARGET_SHARED, error.code)
            assertEquals(line, error.ref)
            assertTrue(error.message.endsWith("script line 3"))
        }
    }

    @Test fun sourceOverridesReleasePinsWithoutDroppingEmptyOrZero() {
        val direct = Override("Other", listOf("pin(tag)"), binding)
        for (replacement in listOf(emptyList(), listOf("nothing()"))) {
            val rows = listOf(direct, Override("Blue.", replacement, binding))
            val expected = if (replacement.isEmpty()) emptyList() else listOf(EmptyAnswer)
            assertEquals(mapOf(refs[0] to expected, refs[2] to listOf(tag)),
                pins.bySource(pinned, rows, null, null).getOrNull())
        }
    }

    @Test fun twoInheritedPinsMustNotShareAnAnswer() {
        val shared = pinned.copy(options = pinned.options.map { it.copy(pins = listOf(tag.id)) })
        val issue = pins.bySource(shared, emptyList(), null, null).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_TARGET_SHARED, issue.code)
        assertEquals(refs[1], issue.ref)
    }

    @Test fun repeatedSourceCannotOverwriteAnotherAnswer() {
        val duplicate = pinned.copy(options = pinned.options + pinned.options.first())
        assertTrue(pins.bySource(duplicate, emptyList(), null, null).problemsOrEmpty().isNotEmpty())
    }

    @Test fun inheritedPinCannotMixWithAGatheredAnswer() {
        val empty = Override("Other", listOf("nothing()"), binding)
        val speech = Override("Blue.", null, binding)
        for (tool in listOf(null, "cross")) {
            val issue = pins.bySource(pinned, listOf(empty, speech), tool, "cross").problemsOrEmpty().single()
            assertEquals(binding, issue.ref)
            assertTrue(issue.message.startsWith("BIND_CROSS_MIXED"))
            assertTrue(issue.message.endsWith("script line 1"))
        }
        val clear = speech.copy(targets = emptyList())
        assertTrue(pins.bySource(pinned, listOf(clear, empty), "cross", null).getOrNull() != null)
    }
}
