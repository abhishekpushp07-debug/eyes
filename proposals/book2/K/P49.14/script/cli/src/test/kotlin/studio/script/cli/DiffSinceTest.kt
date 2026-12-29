package studio.script.cli

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.cli.DiffSince.Episode
import studio.script.cli.DiffSince.Revision
import studio.script.cli.DiffSince.Text
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiffSinceTest {
    private val args = listOf("--since", "tags/r1")
    private val flag = FlagId("A")
    private val pin = PinId("p")
    private val line = Op.Narrate(listOf("v1"))

    private fun episode(
        number: Int,
        ops: List<Op> = listOf(line),
        answers: List<OptionDef> = emptyList(),
        season: String = "s1",
        keys: Map<String, Text> = emptyMap(),
        title: String = "test",
    ): Episode {
        val head = PackHeader(TitleId(title), SeasonId(season), number, "", StoryDate(2026, 1, 1), "")
        val asks = if (answers.isEmpty()) emptyList() else listOf(
            InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Q", null, answers),
        )
        return Episode(EpisodePack(head, ops, asks), keys)
    }

    private fun revision(vararg episodes: Episode) = Revision(episodes.toList(), emptyMap(), emptyMap())

    private fun report(old: Revision, now: Revision): List<String> {
        val lines = mutableListOf<String>()
        val command = DiffSince { if (it == "tags/r1") old to now else null }
        assertEquals(0, command.run(args, lines::add))
        return lines
    }

    @Test
    fun wordingContinuesAndInsertionRestartsOnlyThatEpisode() {
        val old = revision(episode(3), episode(2), episode(1, keys = mapOf("k1" to Text())))
        val edit = episode(1, listOf(Op.Narrate(listOf("v2"))), keys = mapOf("k2" to Text("k1", setOf("fr"))))
        val now = revision(edit, episode(2, listOf(line, line)), episode(3))
        val lines = report(old, now)
        assertEquals(
            listOf(
                "s1/e1 TEXT · Save continues",
                "s1/e2 STRUCTURE · Episode restarts with carried state",
                "s1/e3 SAME · Save continues",
                "Change notes",
                "- s1/e1 TEXT · Save continues",
                "- s1/e1 text key k1 -> k2",
                "- s1/e1 stale translation fr k2",
                "- s1/e2 STRUCTURE · Episode restarts with carried state",
            ),
            lines,
        )
        assertFalse(lines.any { "v1" in it || "v2" in it })
    }

    @Test
    fun renamedFlagReadByTheOldSeasonAndRemovedPinRequireSignature() {
        fun writer(id: FlagId, ops: List<Op>) = episode(1, ops, listOf(OptionDef("A", flags = listOf(id))))
        val read = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(flag, false))), 1)
        val reader = episode(2, listOf(read, line), listOf(OptionDef("B", pins = listOf(pin))))
        val old = revision(writer(flag, listOf(Op.Grant(pin))), reader)
        val now = revision(writer(FlagId("B"), listOf(line)), episode(2))
        val lines = report(old, now)
        assertEquals("s1/e1 BREAKING · season break, writer signature required", lines.first())
        assertTrue("- s1/e1 to s1/e2 removed flag A" in lines)
        assertTrue("- s1/e1 to s1/e2 removed pin p" in lines)
    }

    @Test
    fun missingFlagForANewReaderBreaksButEarlierAndOtherSeasonReadersDoNot() {
        val read = Op.JumpUnless(FlagExpr(listOf(FlagExpr.Term(flag, true))), 1)
        val first = episode(1, listOf(read, line))
        val other = episode(3, listOf(read, line), season = "s2")
        val old = revision(first, episode(2, answers = listOf(OptionDef("A", flags = listOf(flag)))), other)
        val now = revision(first, episode(2), other)
        assertFalse(report(old, now).any { "BREAKING" in it })
        val extra = episode(3, listOf(read, line))
        assertTrue(report(old, revision(first, episode(2), other, extra))[1].contains("BREAKING"))
    }

    @Test
    fun positionChangesRemainBreakingEvenWhenStructureMatches() {
        val options = listOf(OptionDef("A"), OptionDef("B"))
        val old = revision(episode(1, answers = options))
        val now = revision(episode(1, answers = options.reversed()))
        assertTrue("BREAKING" in report(old, now).first())
    }

    @Test
    fun unpairedKeysRemainSeparateAndOldStalenessIsNotReportedAsNew() {
        val base = revision(episode(1))
        val old = base.copy(titleKeys = mapOf("drop" to Text(), "same" to Text(staleIn = setOf("fr"))))
        val now = base.copy(titleKeys = mapOf("same" to Text(staleIn = setOf("fr", "de")), "add" to Text()))
        assertEquals(
            listOf("- title added text key add", "- title stale translation de same", "- title removed text key drop"),
            report(old, now).takeLast(3),
        )
        assertEquals("- No changes reported", report(old, old).last())
    }

    @Test
    fun assetsAreSortedAndOnlyAdditionsAndGrowthAreListed() {
        val old = revision(episode(1)).copy(assetBytes = mapOf("c" to 3L, "a" to 0L, "d" to 1L))
        val now = old.copy(assetBytes = mapOf("c" to 2L, "b" to 0L, "a" to Long.MAX_VALUE, "d" to 1L))
        assertEquals(
            listOf("- asset a grew from 0 to ${Long.MAX_VALUE} bytes", "- asset b added (0 bytes)"),
            report(old, now).drop(2),
        )
    }

    @Test
    fun invalidOrAmbiguousEvidenceProducesNoPartialReport() {
        val old = revision(episode(1)).copy(titleKeys = mapOf("k" to Text()))
        val lines = mutableListOf<String>()
        for (bad in listOf(
            revision(episode(1), episode(1)), revision(episode(1, title = "other")), revision(),
            old.copy(assetBytes = mapOf("a" to -1L)), old.copy(assetBytes = mapOf("bad\nrow" to 1L)),
            old.copy(titleKeys = mapOf("a" to Text("k"), "b" to Text("k"))),
            old.copy(titleKeys = mapOf("a" to Text("unknown"))),
        )) {
            assertEquals(1, DiffSince { old to bad }.run(args, lines::add))
        }
        assertTrue(lines.isEmpty())
    }

    @Test
    fun usageAndMissingRevisionsCannotLeakLocalData() {
        val lines = mutableListOf<String>()
        for (bad in listOf(emptyList(), listOf("a", "b"), listOf("--since", "-x"), args + "x")) {
            assertEquals(2, DiffSince { error("unexpected read") }.run(bad, lines::add))
        }
        assertEquals(1, DiffSince { null }.run(args, lines::add))
        assertEquals(1, DiffSince { throw IOException("local") }.run(args, lines::add))
        assertTrue(lines.isEmpty())
    }
}
