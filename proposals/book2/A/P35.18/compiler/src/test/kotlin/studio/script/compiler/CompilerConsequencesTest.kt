package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.kernel.AppId
import studio.kernel.FlagExpr
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.check.DeadConsequence
import studio.script.compiler.check.DeadConsequence.Pattern
import studio.script.compiler.check.inspectCompiler
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.resolve.Context
import studio.script.compiler.resolve.ThreadTable
import studio.script.model.MeterDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind

class CompilerConsequencesTest {
    private fun ref(line: Int, episode: Int = 1) = SourceRef("fixture-$episode", line)
    private fun episode(number: Int, vararg items: Item) =
        EpisodeAst(number, "", StoryDate(2025, 1, number), "", items.toList())

    private fun option(vararg tokens: String) =
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "label", "result", tokens.toList(), ref(2))

    private fun choice(vararg options: Option) = Item.Choice("prompt", options.toList(), ref(1))
    private fun open(line: Int, expr: String, number: Int = 1) =
        Item.BranchOpen(requireNotNull(FlagExpr.parse(expr).getOrNull()), "", ref(line, number))

    private val setter = choice(option("A", "B"), option())
    private val left = Item.Message("09:00", "sender", "Café 09.30!", false, ref(4))
    private val right = left.copy(text = "CAFE  09:30", ref = ref(7))
    private val meter = MeterDef(MeterId("gauge"), "UP", "DOWN", 0, -2, 2)
    private fun report(vararg episodes: EpisodeAst, changed: SourceRef? = null): DeadConsequence.Review {
        val contexts = episodes.flatMap { it.items }.associate {
            it.ref to if (it.ref == changed) Context.InThread(ThreadId("other")) else Context.InScene
        }
        return DeadConsequence.inspectCompiler(episodes.toList(), listOf(meter), contexts)
    }

    private fun pair(a: Item = left, b: Item = right, second: String = "-A") = episode(
        1, setter, open(3, "A+A"), a, Item.BranchClose(ref(5)),
        open(6, second), b, Item.BranchClose(ref(8)),
    )

    @Test fun sixSyntheticEpisodesGiveFourAdvisoriesAndBothLocations() {
        val start = pair().copy(items = listOf(
            choice(option("A", "B", "C", "C", "UP"), option("C", "UP")),
        ) + pair().items.drop(1))
        val empty = episode(2, open(1, "A", 2), Item.BranchClose(ref(2, 2)))
        val end = episode(6, open(1, "-B+A", 6), Item.Note("private", false, ref(2, 6)), Item.BranchClose(ref(3, 6)))
        val sheet = report(end, empty, episode(4), episode(3), episode(5), start).sheet
        assertEquals(
            listOf(
                "Warnings: 4",
                "WARNING EVERY_OPTION flag=C E1/L1 E1/L2/O1 E1/L2/O2",
                "WARNING IMPERCEPTIBLE flag=B E1/L2/O1 E6/L1",
                "WARNING IDENTICAL flag=A E1/L3 E1/L6",
                "WARNING EMPTY E2/L1 E2/L2",
            ), sheet.trim().lines(),
        )
    }

    @Test fun controlsDuplicatesAndAnUnsetMiddleOptionNeverCountAsEveryOption() {
        val item = choice(option("UP", "A", "A"), option("UP"), option("A", "UP"))
        assertEquals("Warnings: 0\n", report(episode(1, item)).sheet)
    }

    @Test fun preserveSpeakerClockDirectionBodyContextAndOpeningContext() {
        for (b in listOf(right.copy(time = "10:00"), right.copy(who = "other"), right.copy(me = true))) {
            assertEquals(0, report(pair(b = b)).count)
        }
        for (line in listOf(6, 7)) assertEquals(0, report(pair(), changed = ref(line)).count)
        assertEquals(0, report(pair(second = "-A+B")).count)
    }

    @Test fun preserveItemTypesAndPinIdsAfterFolding() {
        val a = Item.Pin(PinId("p"), left.text, "one", ref(4))
        val b = a.copy(title = right.text, ref = ref(7))
        assertEquals(1, report(pair(a, b)).count)
        assertEquals(0, report(pair(a, b.copy(id = PinId("q")))).count)
        assertEquals(0, report(pair(b = Item.Notif(right.text, ref(7)))).count)
    }

    @Test fun branchChoiceDropsOptionLocationsButPreservesFlagsAndFields() {
        val a = setter.copy(ref = ref(4), options = setter.options.map { it.copy(ref = ref(4)) })
        val b = a.copy(ref = ref(7), options = a.options.map { it.copy(ref = ref(7), label = "LABEL!") })
        assertEquals(1, report(pair(a, b)).count)
        assertEquals(0, report(pair(a, b.copy(options = b.options.reversed()))).count)
        val moved = b.options.map { it.copy(label = "", outcome = "label result") }
        assertEquals(0, report(pair(a, b.copy(options = moved))).count)
    }

    private fun checkChoiceField(change: (Item.Choice, String) -> Item.Choice) {
        fun choiceAt(line: Int, text: String): Item.Choice {
            val choice = setter.copy(ref = ref(line), options = setter.options.map { it.copy(ref = ref(line)) })
            return change(choice, text)
        }
        fun checkPair(a: String, b: String, same: Boolean) {
            val warnings = report(pair(choiceAt(4, a), choiceAt(7, b))).warnings
            assertEquals(if (same) listOf(Pattern.IDENTICAL) else emptyList(), warnings.map { it.pattern })
        }
        checkPair("+", "-", false)
        checkPair("+", " + ", true)
        checkPair(" ", "\t", true)
        checkPair(" ", "+", false)
        checkPair("LABEL!", "label", true)
        checkPair("first", "second", false)
    }

    @Test fun aPromptCanConsistOfOneVisibleSymbol() = checkChoiceField { choice, text ->
        choice.copy(prompt = text)
    }

    @Test fun anOptionLabelCanConsistOfOneVisibleSymbol() = checkChoiceField { choice, text ->
        choice.copy(options = listOf(choice.options.first().copy(label = text), choice.options.last()))
    }

    @Test fun anOutcomeCanConsistOfOneVisibleSymbol() = checkChoiceField { choice, text ->
        choice.copy(options = listOf(choice.options.first().copy(outcome = text), choice.options.last()))
    }

    @Test fun originalPunctuationOrACuePreventsImperceptibleWarning() {
        val at = ref(2, 2)
        val start = episode(1, setter)
        fun inspect(item: Item) = report(
            start, episode(2, open(1, "A", 2), item, Item.BranchClose(ref(3, 2))),
        ).warnings.map { it.pattern }
        for (item in listOf(Item.Note("x", false, at), Item.ThreadSwitch("x", at), Item.Notif(" ", at))) {
            assertEquals(listOf(Pattern.IMPERCEPTIBLE), inspect(item))
        }
        for (item in listOf(Item.Notif("!", at), Item.Event("", at), Item.LedgerLine("", emptyList(), at))) {
            assertEquals(emptyList<Pattern>(), inspect(item))
        }
    }

    private val channel = ThreadId("channel")
    private fun table(kind: ThreadKind, problems: List<Problem> = emptyList()): ThreadTable {
        val thread = ThreadDef(channel, "channel", kind, "channel", AppId("chat"))
        return ThreadTable(mapOf(channel to thread), emptyMap(), problems)
    }

    private fun carried(threads: ThreadTable, vararg extra: Item): String {
        val episodes = listOf(
            episode(1, setter),
            episode(2, open(1, "-A", 2), left.copy(ref = ref(2, 2)), *extra, Item.BranchClose(ref(6, 2))),
        )
        val contexts = episodes.flatMap { it.items }.associate { it.ref to Context.InThread(channel) }
        return DeadConsequence.inspectCompiler(episodes, emptyList(), contexts, threads).sheet
    }

    @Test fun aDroppedArchiveMessageDoesNotPayOffACarriedFlag() {
        assertEquals("Warnings: 1\nWARNING IMPERCEPTIBLE flag=A E1/L2/O1 E2/L1\n", carried(table(ThreadKind.ARCHIVE)))
    }

    @Test fun chatAndInferredChatRemainVisible() {
        val chat = table(ThreadKind.CHAT)
        assertEquals("Warnings: 0\n", carried(chat))
        assertEquals("Warnings: 0\n", carried(chat.copy(threads = emptyMap())))
    }

    @Test fun archiveSuppressionAppliesOnlyToMessages() {
        val archive = table(ThreadKind.ARCHIVE)
        assertEquals("Warnings: 0\n", carried(archive, Item.Notif("!", ref(3, 2))))
        assertEquals("Warnings: 0\n", carried(archive, Item.Event("cue", ref(3, 2))))
    }

    @Test fun invalidThreadTablesCannotSupplyVisibility() {
        val problem = Problem(ProblemCode.SEMANTIC_THREAD_UNDECLARED, Severity.WARNING, "check heading")
        val archive = table(ThreadKind.ARCHIVE, listOf(problem))
        assertEquals(carried(table(ThreadKind.ARCHIVE)), carried(archive))
        assertThrows(IllegalArgumentException::class.java) {
            carried(archive.copy(problems = listOf(problem.copy(severity = Severity.ERROR))))
        }
        assertThrows(IllegalArgumentException::class.java) {
            carried(archive.copy(threads = mapOf(ThreadId("other") to archive.threads.getValue(channel))))
        }
    }

    @Test fun incompleteRangesAndDecisionErrorsNeverBecomeACleanSheet() {
        for (input in listOf(episode(1, setter, open(3, "A")), pair(second = "-MISSING"), episode(2))) {
            assertThrows(IllegalArgumentException::class.java) { report(input) }
        }
    }
}
