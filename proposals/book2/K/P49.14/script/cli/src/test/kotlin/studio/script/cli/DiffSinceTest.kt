package studio.script.cli

import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.cli.DiffSince.Episode
import studio.script.cli.DiffSince.Revision
import studio.script.cli.DiffSince.Script
import studio.script.cli.DiffSince.Text
import studio.script.cli.Handoff.Ids
import studio.script.cli.Handoff.Kind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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
    fun removedProducerStillNamesTheRemovalWhenItBreaksTheSeason() {
        val producer = episode(1, listOf(Op.Grant(pin)))
        val reader = episode(2, answers = listOf(OptionDef("A", pins = listOf(pin))))
        val lines = report(revision(producer, reader), revision(reader))
        assertTrue("BREAKING" in lines.first())
        assertTrue("- s1/e1 to s1/e2 removed pin p" in lines)
        assertTrue(lines.any { "s1/e1" in it && "episode removed" in it })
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
    fun matchedKeyReportsOnlyNewStalenessAndLeavesTheOtherKeyAlone() {
        val same = Text(staleIn = setOf("de"))
        val old = episode(1, keys = mapOf("k1" to Text(staleIn = setOf("fr")), "stable" to same))
        val edit = episode(
            1, listOf(Op.Narrate(listOf("v2"))),
            keys = mapOf("k2" to Text("k1", setOf("fr", "de")), "stable" to same),
        )
        val before = revision(old.source("a")).copy(occurrence = tag.revision, tag = tag.id)
        val after = revision(edit.source("a", "v2")).copy(occurrence = current)
        val result = assertNotNull(compare(before, after))
        assertFalse(result.seasonBreak)
        assertEquals(listOf("a"), result.changedScripts)
        assertEquals(report(before, after), result.lines)
        assertEquals(
            listOf(
                "s1/e1 TEXT · Save continues",
                "Change notes",
                "- s1/e1 TEXT · Save continues",
                "- s1/e1 text key k1 -> k2",
                "- s1/e1 stale translation de k2",
            ),
            result.lines,
        )
    }

    @Test
    fun comparatorDoesNotMatchAnUnpairedKeyOrHideItsStaleLocale() {
        val base = revision(episode(1))
        val stale = Text(staleIn = setOf("fr"))
        val old = base.copy(titleKeys = sortedMapOf(String.CASE_INSENSITIVE_ORDER, "k" to stale))
        val now = base.copy(titleKeys = sortedMapOf(String.CASE_INSENSITIVE_ORDER, "K" to stale))
        assertEquals(
            listOf("- title added text key K", "- title stale translation fr K", "- title removed text key k"),
            report(old, now).drop(2),
        )
    }

    @Test
    fun staleLocaleMembershipUsesExactIdentifiers() {
        val base = revision(episode(1))
        val locales = sortedSetOf(String.CASE_INSENSITIVE_ORDER, "FR", "de")
        val old = base.copy(titleKeys = mapOf("k" to Text(staleIn = locales)))
        val now = base.copy(titleKeys = mapOf("k" to Text(staleIn = setOf("fr", "de"))))
        assertEquals(listOf("- title stale translation fr k"), report(old, now).drop(2))
    }

    @Test
    fun distinctAssetSpellingCannotBorrowTheOldSize() {
        val base = revision(episode(1))
        val old = base.copy(assetBytes = sortedMapOf(String.CASE_INSENSITIVE_ORDER, "a" to 4L, "b" to 1L))
        val now = base.copy(assetBytes = mapOf("A" to 2L, "b" to 3L))
        assertEquals(listOf("- asset A added (2 bytes)", "- asset b grew from 1 to 3 bytes"), report(old, now).drop(2))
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

    private val tag = Handoff.Tag("tag1", Handoff.Revision())
    private val current = Handoff.Revision(tag)

    private fun Episode.source(id: String, version: String = "v1") = copy(script = Script(id, version))

    private fun compare(old: Revision, now: Revision) =
        DiffSince { old to now }.project(tag.id, tag.revision, current)

    @Test
    fun sourceIdentitySurvivesIdenticalPacksAndEqualInventoryCounts() {
        val old = revision(episode(1).source("a"), episode(2).source("b"), episode(3).source("c"))
            .copy(occurrence = tag.revision, tag = tag.id)
        val now = revision(episode(3).source("c"), episode(2).source("d"), episode(1).source("a", "v2"))
            .copy(occurrence = current)
        val result = assertNotNull(compare(old, now))
        assertEquals(listOf("a", "b", "d"), result.changedScripts)
        assertEquals(listOf("b"), result.removedScripts)
        assertFalse(result.seasonBreak)
        assertEquals("- No changes reported", result.lines.last())
        val reordered = old.copy(episodes = old.episodes.reversed(), occurrence = current)
        assertEquals(emptyList(), assertNotNull(compare(old, reordered)).changedScripts)
        val moved = revision(episode(1).source("b"), episode(2).source("a"), episode(3).source("c"))
            .copy(occurrence = current)
        assertEquals(listOf("a", "b"), assertNotNull(compare(old, moved)).changedScripts)
    }

    @Test
    fun projectionNeedsDistinctPinnedOccurrencesAndEveryScriptWitness() {
        val a = episode(1).source("a")
        val old = revision(a).copy(occurrence = tag.revision, tag = tag.id)
        val now = revision(a).copy(occurrence = current)
        val unopened = DiffSince { error("unexpected read") }
        assertNull(unopened.project(tag.id, current, current))
        assertNull(unopened.project("../tag", tag.revision, current))
        for (bad in listOf(
            old.copy(occurrence = null), old.copy(occurrence = Handoff.Revision()), old.copy(tag = "tag2"),
            old.copy(episodes = listOf(episode(1))), old.copy(episodes = listOf(a, episode(2).source("a"))),
        )) assertNull(compare(bad, now))
        for (bad in listOf(
            now.copy(occurrence = Handoff.Revision(tag)), now.copy(episodes = listOf(episode(1))),
            now.copy(episodes = listOf(a.source("a", " "))), now.copy(episodes = listOf(a.source("b/c"))),
            now.copy(assetBytes = mapOf("bad" to -1L)),
        )) assertNull(compare(old, bad))
    }

    @Test
    fun stableScriptsDoNotHideABreakInCompiledAnswers() {
        val options = listOf(OptionDef("A"), OptionDef("B"))
        val old = revision(episode(1, answers = options).source("a")).copy(occurrence = tag.revision, tag = tag.id)
        val now = revision(episode(1, answers = options.reversed()).source("a")).copy(occurrence = current)
        val result = assertNotNull(compare(old, now))
        assertTrue(result.seasonBreak)
        assertEquals(emptyList(), result.changedScripts)
    }

    @Test
    fun builderReconcilesRemovedAndChangedIdsAndRetainsAnExplicitBreak() {
        val producer = episode(1, listOf(Op.Grant(pin))).source("a")
        val reader = episode(2, answers = listOf(OptionDef("A", pins = listOf(pin))))
        val old = revision(producer, reader.source("b")).copy(occurrence = tag.revision, tag = tag.id)
        val now = revision(reader.source("b", "v2")).copy(occurrence = current)
        var claimed = emptyList<String>()
        var reads = 0
        val input = object : Handoff.Inputs {
            override val revision = current
            override fun current() = true
            override fun expected(kind: Kind) = when (kind) {
                Kind.CHANGED_SCRIPTS -> Ids(current, kind, claimed, tag, claimed.filter { it == "a" })
                Kind.DIFF -> Ids(current, kind, listOf(tag.id))
                else -> Ids(current, kind, emptyList())
            }
            override fun listed(kind: Kind) = expected(kind)
            override fun artLedger() = null
            override fun owedPapers() = null
            override fun paperWriting() = null
            override fun paperScans() = null
            override fun diff(): Handoff.Diff {
                val result = assertNotNull(DiffSince { name ->
                    assertEquals(tag.id, name)
                    reads++
                    old to now
                }.project(tag.id, tag.revision, current))
                assertEquals(listOf("a"), result.removedScripts)
                val since = Handoff.Tag(result.tag, result.baseline)
                val ids = Ids(result.current, Kind.CHANGED_SCRIPTS, result.changedScripts, since, result.removedScripts)
                return Handoff.Diff(result.current, result.tag, result.seasonBreak, result.baseline, ids)
            }
        }
        val builder = Handoff(current) { input }
        for (mask in 0 until 8) {
            claimed = listOf("c", "b", "a").filterIndexed { i, _ -> mask and (1 shl i) != 0 }
            val index = builder.index(listOf("--to", "builder"))
            if (mask == 6) {
                assertNotNull(index)
                assertEquals(true, index.seasonBreak)
                assertEquals(listOf("a"), index.removedScripts)
                assertEquals(listOf("b"), index.payloadScripts)
            } else assertNull(index)
        }
        assertEquals(8, reads)
    }

    @Test
    fun sameSizeSwapCannotHideAReaddedScriptOnEitherSide() {
        val a = episode(1).source("a")
        val b = episode(1).source("b")
        val old = revision(a).copy(occurrence = tag.revision, tag = tag.id)
        val now = revision(b).copy(occurrence = current)
        for (baseline in listOf(false, true)) {
            val rows = object : List<Episode> by listOf(a) {
                var first = true
                override fun iterator(): Iterator<Episode> {
                    val row = if (first == baseline) a else b
                    first = false
                    return listOf(row).iterator()
                }
            }
            if (baseline) assertNull(compare(old.copy(episodes = rows), now))
            else assertNull(compare(old, now.copy(episodes = rows)))
        }
    }

    @Test
    fun invalidatedEpisodeIteratorProducesNeitherAProjectionNorAPartialReport() {
        val a = episode(1).source("a")
        val rows = object : List<Episode> by listOf(a) {
            override fun iterator(): Iterator<Episode> = throw ConcurrentModificationException()
        }
        val old = revision(a).copy(occurrence = tag.revision, tag = tag.id)
        val now = revision().copy(episodes = rows, occurrence = current)
        assertNull(compare(old, now))
        val lines = mutableListOf<String>()
        assertEquals(1, DiffSince { old to now }.run(args, lines::add))
        assertTrue(lines.isEmpty())
    }

    @Test
    fun reportingTitleChangesCannotRestoreADeletedSourceBehindTheProjection() {
        val a = episode(1).source("a")
        val rows = mutableListOf(episode(1).source("b"))
        val keys = object : Map<String, Text> by emptyMap() {
            override val keys: Set<String>
                get() {
                    rows[0] = a
                    return emptySet()
                }
        }
        val old = revision(a).copy(occurrence = tag.revision, tag = tag.id)
        val now = revision().copy(occurrence = current, episodes = rows, titleKeys = keys)
        assertNull(compare(old, now))
        assertEquals(a, rows.single())
    }

    private fun <T> changing(first: T, next: T) = object : AbstractList<T>() {
        override val size = 1
        private var reads = 0
        override fun get(index: Int): T = if (reads++ == 0) first else next
    }

    @Test
    fun sameSizeGrantLossCannotLookSafeToTheBuilderWhileDoctorWarns() {
        val writer = episode(1, listOf(Op.Grant(pin))).source("a")
        val reader = episode(2, answers = listOf(OptionDef("A", pins = listOf(pin)))).source("b")
        val old = revision(writer, reader).copy(occurrence = tag.revision, tag = tag.id)
        fun latest() = revision(episode(1, changing(Op.Grant(pin), Op.Enter)).source("a"), reader)
            .copy(occurrence = current)
        assertNull(compare(old, latest()))
        val lines = mutableListOf<String>()
        assertEquals(1, DiffSince { old to latest() }.run(args, lines::add))
        assertTrue(lines.isEmpty())
    }

    @Test
    fun nestedChangesInAReaderOrProducerWithholdTheComparisonAtEitherEnd() {
        val term = FlagExpr.Term(flag, false)
        val proof = Target.Pin(pin)
        val cases = listOf<() -> Episode>(
            { episode(1, answers = listOf(OptionDef("A", pins = changing(pin, PinId("q"))))) },
            { episode(1, answers = listOf(OptionDef("A", flags = changing(flag, FlagId("B"))))) },
            { episode(1, answers = changing(OptionDef("A"), OptionDef("B"))) },
            { episode(1, listOf(Op.JumpUnless(FlagExpr(changing(term, FlagExpr.Term(flag, true))), 0))) },
            { episode(1, answers = listOf(OptionDef("A", outcome = changing(line, Op.Enter)))) },
            { episode(1, answers = listOf(OptionDef("A", targets = listOf(Target.Sequence(
                changing(proof, Target.Pin(PinId("q"))),
            ))))) },
        )
        val stable = episode(1).source("a")
        fun before(e: Episode) = revision(e).copy(occurrence = tag.revision, tag = tag.id)
        fun after(e: Episode) = revision(e).copy(occurrence = current)
        for ((index, row) in cases.withIndex()) {
            assertNull(compare(before(row().source("a")), after(stable)), "baseline case $index")
            assertNull(compare(before(stable), after(row().source("a"))), "current case $index")
        }
    }

    @Test
    fun aPartialNestedListCannotHideTheRemovedPin() {
        val broken = object : List<Op> by listOf(Op.Grant(pin)) {
            override fun iterator(): Iterator<Op> = emptyList<Op>().iterator()
        }
        val reader = episode(2, answers = listOf(OptionDef("A", pins = listOf(pin)))).source("b")
        val old = revision(episode(1, broken).source("a"), reader).copy(occurrence = tag.revision, tag = tag.id)
        val now = revision(episode(1).source("a"), reader).copy(occurrence = current)
        assertNull(compare(old, now))
    }

    @Test
    fun changingLocalesAndAssetsCannotYieldPartialChangeNotes() {
        val old = revision(episode(1).source("a")).copy(occurrence = tag.revision, tag = tag.id)
        val currentRow = old.episodes.single()
        val stale = mutableSetOf("fr")
        val sizes = mutableMapOf("a" to 3L)
        val keys = object : Map<String, Text> by mapOf("k" to Text()) {
            override val keys: Set<String>
                get() {
                    stale.clear()
                    sizes.clear()
                    return setOf("k")
                }
        }
        val before = old.copy(titleKeys = mapOf("k" to Text(staleIn = stale)), assetBytes = sizes)
        val after = revision(currentRow).copy(titleKeys = keys, occurrence = current)
        assertNull(compare(before, after))
        assertTrue(stale.isEmpty() && sizes.isEmpty())
    }
}
