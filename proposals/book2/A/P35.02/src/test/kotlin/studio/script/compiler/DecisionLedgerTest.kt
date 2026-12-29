package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.MeterId
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.report.DecisionLedger
import studio.script.compiler.report.DecisionLedger.Kind
import studio.script.compiler.report.DecisionLedger.Read
import studio.script.compiler.report.DecisionLedger.Setter
import studio.script.model.MeterDef
import java.nio.file.Files

class DecisionLedgerTest {
    @get:Rule val temp = TemporaryFolder()
    private val meter = MeterDef(MeterId("gauge"), "G+", "G-", 0, -1, 1)
    private fun ref(line: Int) = SourceRef("unpublished", line)
    private fun episode(n: Int, vararg items: Item) = EpisodeAst(n, "", StoryDate(2025, 1, 1), "", items.toList())
    private fun option(line: Int, vararg tokens: String) =
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "hidden", "", tokens.toList(), ref(line))
    private fun choice(line: Int, vararg options: Option) = Item.Choice("private", options.toList(), ref(line))
    private fun read(line: Int, expr: String) = arrayOf(
        Item.BranchOpen(checkNotNull(FlagExpr.parse(expr).getOrNull()), "internal", ref(line)),
        Item.BranchClose(ref(line + 1)),
    )

    @Test fun classesAndPolarityIncludeLocalAndLaterReads() {
        val first = episode(1, choice(1, option(2, "OLD", "HERE", "LATER")), *read(3, "OLD-HERE"))
        val next = episode(2, choice(1, option(2, "OLD")), *read(4, "-OLD"))
        val report = DecisionLedger.build(listOf(next, first))
        assertTrue(report.problems.isEmpty())
        assertEquals(Kind.CARRIED, report.flags.getValue(FlagId("OLD")).kind)
        assertEquals(listOf(Read(1, 3, false), Read(2, 4, true)), report.flags.getValue(FlagId("OLD")).reads)
        assertEquals(Kind.LOCAL, report.flags.getValue(FlagId("HERE")).kind)
        assertEquals(Kind.PROMISE, report.flags.getValue(FlagId("LATER")).kind)
        assertEquals(report.flags, DecisionLedger.build(listOf(first, next)).flags)
    }

    @Test fun twoOptionsCanSetTheSameFlagAtTheSameSourceLine() {
        val item = choice(7, option(8, "BOTH", "BOTH"), option(8, "BOTH"))
        val row = DecisionLedger.build(listOf(episode(1, item, *read(9, "BOTH+BOTH")))).flags.getValue(FlagId("BOTH"))
        assertEquals(listOf(Setter(1, 7, 8, 1), Setter(1, 7, 8, 2)), row.setters)
        assertEquals(listOf(Read(1, 9, false)), row.reads)
    }

    @Test fun misspellingIsAnErrorAndASingleAdvisoryPair() {
        val item = choice(1, option(2, "LAMP"))
        val report = DecisionLedger.build(listOf(episode(1, item, *read(4, "-LAMB"))))
        assertEquals(ProblemCode.SEMANTIC_FLAG_NEVER_SET, report.problems.single().code)
        assertEquals(ref(4), report.problems.single().ref)
        assertEquals(Kind.ORPHAN, report.flags.getValue(FlagId("LAMB")).kind)
        assertEquals(FlagId("LAMB") to FlagId("LAMP"), report.nearNames.single())
    }

    @Test fun insertionAndDeletionIncludeEndsButExcludeTransposition() {
        val item = choice(1, option(2, "BA", "AB", "ABC", "AXBC", "ZABC", "ZZ"))
        val pairs = DecisionLedger.build(listOf(episode(1, item))).nearNames
        assertEquals(listOf("AB/ABC", "ABC/AXBC", "ABC/ZABC"), pairs.map { "${it.first}/${it.second}" })
    }

    @Test fun meterOccurrencesSeparateFromFlagsAndClamping() {
        val item = choice(1, option(2, "G+", "G+", "G-"), option(3, "G+", "NEXT"))
        val report = DecisionLedger.build(listOf(episode(1, item), episode(2)), listOf(meter))
        assertEquals(listOf(3L, -1L, 0L, 0L), report.meters.map { it.total })
        assertEquals(listOf("G+", "G-", "G+", "G-"), report.meters.map { it.token })
        assertEquals(setOf(FlagId("NEXT")), report.flags.keys)
    }

    @Test fun controlThatLooksLikeAFlagStillBelongsToTheMeter() {
        val item = choice(1, option(2, "UP"))
        val report = DecisionLedger.build(listOf(episode(1, item)), listOf(meter.copy(up = "UP")))
        assertTrue(report.flags.isEmpty())
        assertEquals(1L, report.meters.first().total)
    }

    @Test fun conflictingManifestTokensAreAnError() {
        val other = meter.copy(id = MeterId("other"), down = "OTHER")
        val report = DecisionLedger.build(listOf(episode(1)), listOf(other, meter))
        assertEquals(ProblemCode.SEMANTIC_DUPLICATE_ID, report.problems.single().code)
    }

    @Test fun futureSetterDoesNotTurnAnInvalidReadIntoALocalRead() {
        val first = episode(1, *read(1, "A+B"), choice(3, option(4, "A")))
        val report = DecisionLedger.build(listOf(first, episode(2, choice(1, option(2, "B")))))
        assertNull(report.flags.getValue(FlagId("A")).kind)
        assertNull(report.flags.getValue(FlagId("B")).kind)
        assertEquals(setOf(ProblemCode.SEMANTIC_BRANCH_FUTURE_FLAG, ProblemCode.SEMANTIC_FLAG_NEVER_SET),
            report.problems.map { it.code }.toSet())
    }

    @Test fun emptyDuplicateAndGappedSequencesHaveDiagnostics() {
        for (episodes in listOf(emptyList(), listOf(episode(1), episode(1)), listOf(episode(1), episode(3)))) {
            assertEquals(ProblemCode.SEMANTIC_EPISODE_SEQUENCE, DecisionLedger.build(episodes).problems.single().code)
        }
    }

    @Test fun malformedTokenDoesNotBecomeAFlag() {
        val report = DecisionLedger.build(listOf(episode(1, choice(1, option(2, "bad")))))
        assertTrue(report.flags.isEmpty())
        assertEquals(ProblemCode.ID_INVALID, report.problems.single().code)
    }

    @Test fun writerReplacesBothReportsAndOmitsStoryAndPathData() {
        val dir = temp.newFolder("build").toPath()
        val tree = episode(1, choice(1, option(2, "AX", "G+")), *read(4, "-AY"))
        val report = DecisionLedger.build(listOf(tree), listOf(meter))
        val csv = dir.resolve("decision-ledger.csv")
        val json = dir.resolve("decision-ledger.json")
        report.write(dir)
        assertEquals(6, Files.readAllLines(csv).size)
        assertTrue(Files.readString(csv).contains("\"set\",\"AX\",\"promise\",\"1\",\"2\",\"1\",\"1\""))
        assertTrue(Files.readString(json).contains("\"detail\":\"negated\""))
        for (file in listOf(csv, json)) {
            assertFalse(Regex("hidden|private|unpublished|internal").containsMatchIn(Files.readString(file)))
        }
        DecisionLedger.build(listOf(episode(1))).write(dir)
        assertEquals("[]\n", Files.readString(json))
        assertEquals(1, Files.readAllLines(csv).size)
        assertEquals(2, dir.toFile().listFiles()!!.size)
    }

    @Test fun otherDestinationsAreRejected() {
        val dir = temp.newFolder("resources").toPath()
        assertThrows(IllegalArgumentException::class.java) { DecisionLedger.build(listOf(episode(1))).write(dir) }
        assertTrue(dir.toFile().listFiles()!!.isEmpty())
    }
}
