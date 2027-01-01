package studio.script.cli

import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.util.concurrent.CancellationException
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.cli.Handoff.Audience
import studio.script.cli.Handoff.Destination
import studio.script.cli.Handoff.Diff
import studio.script.cli.Handoff.Ids
import studio.script.cli.Handoff.Image
import studio.script.cli.Handoff.Inventory
import studio.script.cli.Handoff.Kind
import studio.script.cli.Handoff.OwedPaper
import studio.script.cli.Handoff.Revision
import studio.script.cli.Handoff.Supply
import studio.script.cli.Handoff.Tag
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.compiler.report.PaceReport.Route
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

class HandoffTest {
    @get:Rule val scratch = TemporaryFolder()
    private val writer = listOf("--to", "writer")
    private val builder = listOf("--to", "builder")
    private val day = LocalDate.of(2030, 1, 2)

    private fun destination(): Destination {
        val checkout = scratch.newFolder("work").toPath().toRealPath()
        val build = scratch.newFolder("work-private").toPath().toRealPath()
        return Destination(checkout, build, build.resolve("handoff-writer-$day.zip"), day)
    }

    private class Fixture : Handoff.Inputs {
        val tag = Tag("tag1", Revision())
        override var revision = Revision(tag)
        fun changes(ids: List<String>, since: Tag? = tag, removed: List<String>? = null) =
            Ids(revision, Kind.CHANGED_SCRIPTS, ids, since, removed)

        fun scripts(ids: List<String>, removed: List<String>?) {
            expected[Kind.CHANGED_SCRIPTS] = changes(ids, removed = removed)
            listed[Kind.CHANGED_SCRIPTS] = changes(ids.reversed(), removed = removed?.reversed())
            diff = Diff(revision, tag.id, true, tag.revision, changes(ids, removed = removed))
        }
        val expected = mapOf(
            Kind.WRITING to listOf("w2", "w1"),
            Kind.ART to listOf("e2-a", "e1-a"),
            Kind.VOICE_AND_SOUND to listOf("v1"),
            Kind.TRANSLATION to listOf("t1"),
            Kind.MODELS to emptyList(),
            Kind.STORE_TEXTS to listOf("s1"),
            Kind.PACE to listOf("e2", "e1"),
            Kind.STORYBOARDS to listOf("e1", "e2"),
            Kind.CHANGED_SCRIPTS to listOf("c1"),
            Kind.ANSWERS to listOf("r1"),
            Kind.DIFF to listOf("tag1"),
        ).mapValues { (kind, ids) ->
            if (kind == Kind.CHANGED_SCRIPTS) changes(ids) else Ids(revision, kind, ids)
        }.toMutableMap()
        val listed = expected.mapValues { (_, batch) ->
            Ids(revision, batch.kind, batch.values.reversed(), batch.since)
        }.toMutableMap()
        var ledger: Inventory<Image>? = Inventory(revision, listOf(
            Image(2, "a", Supply.PLACEHOLDER),
            Image(1, "a", Supply.MISSING, scan = true),
            Image(1, "b", Supply.PRESENT, scan = true),
        ))
        var papers: Inventory<OwedPaper>? = Inventory(revision, listOf(
            OwedPaper(1, "p", scan = "a", writing = "w2"),
            OwedPaper(1, "q", scan = "a"),
        ))
        var scans: Ids? = Ids(revision, Kind.ART, listOf("e1-a"))
        var writing: Ids? = Ids(revision, Kind.WRITING, listOf("w2"))
        var diff: Diff? = Diff(revision, "tag1", true, tag.revision, changes(listOf("c1")))
        var current: () -> Boolean = { true }
        val reads = mutableListOf<Audience>()
        val handoff = Handoff(revision) { this }

        override fun expected(kind: Kind) = expected[kind].also { reads += kind.audience }
        override fun listed(kind: Kind) = listed[kind].also { reads += kind.audience }
        override fun artLedger() = ledger.also { reads += Audience.WRITER }
        override fun owedPapers() = papers.also { reads += Audience.WRITER }
        override fun paperWriting() = writing.also { reads += Audience.WRITER }
        override fun paperScans() = scans.also { reads += Audience.WRITER }
        override fun diff() = diff.also { reads += Audience.BUILDER }
        override fun current() = current.invoke()
    }

    @Test fun writerCountsMatchEveryListIncludingZeroAndSharedScansCountOnce() {
        val f = Fixture()
        val index = assertNotNull(f.handoff.index(writer))
        assertEquals(Audience.WRITER, index.audience)
        assertEquals(setOf(Audience.WRITER), f.reads.toSet())
        assertNull(index.seasonBreak)
        assertNull(index.removedScripts)
        assertNull(index.payloadScripts)
        assertEquals(
            mapOf(
                Kind.WRITING to 2, Kind.ART to 2, Kind.VOICE_AND_SOUND to 1, Kind.TRANSLATION to 1,
                Kind.MODELS to 0, Kind.STORE_TEXTS to 1, Kind.PACE to 2, Kind.STORYBOARDS to 2,
            ),
            index.counts,
        )
        assertEquals(index.counts, index.lists.mapValues { it.value.size })
        for ((kind, ids) in index.lists) assertEquals(f.expected.getValue(kind).values.sorted(), ids)
    }

    @Test fun writerInventoryRoundTripsEveryCountAndOrderedIdWithoutTouchingTheDestination() {
        val f = Fixture()
        val d = destination()
        val bytes = assertNotNull(f.handoff.writerInventory(d))
        val expected = mapOf(
            "writing.txt" to listOf("w1", "w2"),
            "art.txt" to listOf("e1-a", "e2-a"),
            "voice_and_sound.txt" to listOf("v1"),
            "translation.txt" to listOf("t1"),
            "models.txt" to emptyList(),
            "store_texts.txt" to listOf("s1"),
            "pace.txt" to listOf("e1", "e2"),
            "storyboards.txt" to listOf("e1", "e2"),
        )
        ZipInputStream(bytes.inputStream()).use { zip ->
            fun read(name: String): String {
                assertEquals(name, assertNotNull(zip.nextEntry).name)
                return zip.readBytes().decodeToString(throwOnInvalidSequence = true)
            }
            val table = read("index.tsv").split('\n')
            assertEquals(listOf("file\tcount") + expected.map { (name, ids) -> "$name\t${ids.size}" } + "", table)
            for ((name, ids) in expected) assertEquals(ids.joinToString("") { "$it\n" }, read(name))
            assertNull(zip.nextEntry)
        }
        assertContentEquals(bytes, f.handoff.writerInventory(d))
        assertEquals(setOf(Audience.WRITER), f.reads.toSet())
        for (dir in listOf(d.checkout, d.build)) Files.list(dir).use { assertEquals(0L, it.count()) }
    }

    @Test fun writerInventoryRequiresAnEligibleDestinationAndAValidatedWriterSnapshot() {
        val d = destination()
        val unopened = Handoff(Revision()) { throw AssertionError() }
        val tracked = d.copy(build = d.checkout, target = d.checkout.resolve(d.target.fileName))
        assertNull(unopened.writerInventory(tracked))
        for (id in listOf("t2", "é")) {
            val f = Fixture()
            f.listed[Kind.TRANSLATION] = Ids(f.revision, Kind.TRANSLATION, listOf(id))
            if (id == "é") f.expected[Kind.TRANSLATION] = f.listed.getValue(Kind.TRANSLATION)
            assertNull(f.handoff.writerInventory(d))
        }
        val stale = Fixture()
        stale.revision.retire()
        assertNull(stale.handoff.writerInventory(d))
    }

    @Test fun writerRefusesAnotherCheckoutBeforeEnrollment() {
        val d = destination()
        val nested = Files.createDirectories(d.build.resolve("out/private"))
        val deep = d.copy(build = nested, target = nested.resolve(d.target.fileName))
        var calls = 0
        val unopened = Handoff(Revision()) {
            calls++
            null
        }
        val marker = d.build.resolve(".git")
        Files.createDirectory(marker)
        assertNull(unopened.writerInventory(d))
        assertNull(unopened.writerInventory(deep))
        Files.delete(marker)
        Files.createFile(marker)
        assertNull(unopened.writerInventory(deep))
        Files.delete(marker)
        Files.createSymbolicLink(marker, d.build.resolve("absent"))
        assertNull(unopened.writerInventory(deep))
        assertEquals(0, calls)
        Files.delete(marker)
        Files.createDirectory(d.checkout.resolve(".git"))
        assertNotNull(Fixture().handoff.writerInventory(deep))
        assertTrue(Files.notExists(deep.target))
    }

    @Test fun writerRejectsCheckoutAppearingDuringCollectionAndRetiresThePin() {
        val d = destination()
        val f = Fixture()
        val marker = d.build.resolve(".git")
        f.current = {
            if (Files.notExists(marker)) Files.createFile(marker)
            true
        }
        assertNull(f.handoff.writerInventory(d))
        Files.delete(marker)
        f.current = { true }
        assertNull(f.handoff.writerInventory(d))
        assertTrue(Files.notExists(d.target))
    }

    @Test fun builderKeepsExplicitBreakAndRequiresLastTagEvidence() {
        val f = Fixture()
        val index = assertNotNull(f.handoff.index(builder))
        assertEquals(Audience.BUILDER, index.audience)
        assertEquals(setOf(Audience.BUILDER), f.reads.toSet())
        assertEquals(setOf(Kind.DIFF, Kind.CHANGED_SCRIPTS, Kind.ANSWERS), index.lists.keys)
        assertEquals(true, index.seasonBreak)
        val changes = f.changes(listOf("c1"))
        f.diff = Diff(f.revision, "tag1", false, f.tag.revision, changes)
        assertEquals(false, assertNotNull(f.handoff.index(builder)).seasonBreak)
        for (diff in listOf(
            null, Diff(Revision(f.tag), "tag1", false, f.tag.revision, changes),
            Diff(f.revision, "tag2", true, f.tag.revision, changes),
        )) {
            f.diff = diff
            assertNull(f.handoff.index(builder))
        }
    }

    @Test fun builderNeedsAnIndependentTagEvenWhenEverySourceAgrees() {
        val unopened = Handoff(Revision()) { throw AssertionError() }
        assertNull(unopened.index(builder))
        val f = Fixture()
        val other = f.tag.copy(id = "tag2")
        val changes = f.changes(listOf("c1"), other)
        for (source in listOf(f.expected, f.listed)) {
            source[Kind.DIFF] = Ids(f.revision, Kind.DIFF, listOf(other.id))
            source[Kind.CHANGED_SCRIPTS] = changes
        }
        f.diff = Diff(f.revision, other.id, true, other.revision, changes)
        assertNull(f.handoff.index(builder))
    }

    @Test fun movedTagAndUnboundEvidenceFailAtEverySource() {
        val f = Fixture()
        val original = assertNotNull(f.diff)
        val kind = Kind.CHANGED_SCRIPTS
        val moved = f.tag.copy(revision = Revision())
        for (tag in listOf(null, moved, f.tag.copy(id = "tag2"))) {
            val changes = f.changes(listOf("c1"), tag)
            for (source in listOf(f.expected, f.listed)) {
                val saved = source.put(kind, changes)!!
                assertNull(f.handoff.index(builder))
                source[kind] = saved
            }
            f.diff = Diff(f.revision, "tag1", true, f.tag.revision, changes)
            assertNull(f.handoff.index(builder))
            f.diff = original
        }
        for (baseline in listOf(null, moved.revision, f.revision)) {
            f.diff = Diff(f.revision, "tag1", true, baseline, original.changedScripts)
            assertNull(f.handoff.index(builder))
        }
    }

    @Test fun matchingListsMustEqualTheExactDiffProjectionIncludingEmpty() {
        val f = Fixture()
        val candidates = listOf("c1", "c2", "c3")
        fun subset(mask: Int) = candidates.filterIndexed { i, _ -> mask and (1 shl i) != 0 }
        for (actual in 0 until 8) {
            f.diff = Diff(f.revision, "tag1", false, f.tag.revision, f.changes(subset(actual)))
            for (claimed in 0 until 8) {
                f.expected[Kind.CHANGED_SCRIPTS] = f.changes(subset(claimed))
                f.listed[Kind.CHANGED_SCRIPTS] = f.changes(subset(claimed).reversed())
                val index = f.handoff.index(builder)
                assertEquals(actual == claimed, index != null, "actual $actual claimed $claimed")
                if (index != null) assertEquals(subset(actual), index.lists[Kind.CHANGED_SCRIPTS])
            }
        }
    }

    @Test fun diffProjectionCannotBeMissingDuplicatedRetypedOrReplayed() {
        val f = Fixture()
        for (changes in listOf(
            null, f.changes(listOf("c1", "c1")),
            Ids(f.revision, Kind.ANSWERS, listOf("c1"), f.tag),
            Ids(Revision(f.tag), Kind.CHANGED_SCRIPTS, listOf("c1"), f.tag),
        )) {
            f.diff = Diff(f.revision, "tag1", false, f.tag.revision, changes)
            assertNull(f.handoff.index(builder))
        }
    }

    @Test fun deletionMetadataMustAgreeAcrossAllThreeBatchesIncludingEmptyAndUnknown() {
        val f = Fixture()
        val ids = listOf("a", "b", "c")
        fun subset(mask: Int) = if (mask < 0) null else ids.filterIndexed { i, _ -> mask and (1 shl i) != 0 }
        for (expected in -1..7) for (listed in -1..7) for (actual in -1..7) {
            f.expected[Kind.CHANGED_SCRIPTS] = f.changes(ids, removed = subset(expected))
            f.listed[Kind.CHANGED_SCRIPTS] = f.changes(ids.reversed(), removed = subset(listed)?.reversed())
            f.diff = Diff(f.revision, f.tag.id, false, f.tag.revision, f.changes(ids, removed = subset(actual)))
            val index = f.handoff.index(builder)
            assertEquals(expected == listed && listed == actual, index != null, "$expected $listed $actual")
            if (index == null) continue
            val removed = subset(actual)
            assertEquals(ids, index.lists[Kind.CHANGED_SCRIPTS])
            assertEquals(3, index.counts[Kind.CHANGED_SCRIPTS])
            assertEquals(removed, index.removedScripts)
            assertEquals(removed?.let { ids - it.toSet() }, index.payloadScripts)
            assertEquals(false, index.seasonBreak)
        }
    }

    @Test fun removedIdsAreNeverPayloadsEvenAfterProviderMutation() {
        val f = Fixture()
        val changed = mutableListOf("new", "old", "edited")
        val removed = mutableListOf("old")
        f.scripts(changed, removed)
        val index = assertNotNull(f.handoff.index(builder))
        removed.clear()
        changed.clear()
        assertEquals(listOf("old"), index.removedScripts)
        val current = mapOf("new" to 2, "edited" to 1)
        assertEquals(listOf(1, 2), assertNotNull(index.payloadScripts).map(current::getValue))
        assertEquals(true, index.seasonBreak)
        f.scripts(emptyList(), emptyList())
        assertEquals(emptyList(), assertNotNull(f.handoff.index(builder)).payloadScripts)
    }

    @Test fun agreedDuplicatesUnknownIdsAndMisplacedDeletionsFail() {
        val f = Fixture()
        for (invalid in listOf(listOf("a", "a"), listOf("b"), listOf("../a"))) {
            f.scripts(listOf("a"), invalid)
            assertNull(f.handoff.index(builder))
        }
        f.scripts(listOf("a"), emptyList())
        for (kind in listOf(Kind.ANSWERS, Kind.WRITING)) {
            val batch = Ids(f.revision, kind, listOf("a"), removedScripts = listOf("a"))
            f.expected[kind] = batch
            f.listed[kind] = batch
            assertNull(f.handoff.index(if (kind == Kind.ANSWERS) builder else writer))
        }
    }

    private fun Fixture.lazyBatch(source: Int, rows: List<String>, deletions: Boolean = true) {
        val changed = listOf("a", "b", "keep")
        val removed = listOf("a", "b")
        scripts(changed, removed)
        val batch = if (deletions) changes(changed, removed = rows) else changes(rows, removed = removed)
        when (source) {
            0 -> expected[Kind.CHANGED_SCRIPTS] = batch
            1 -> listed[Kind.CHANGED_SCRIPTS] = batch
            2 -> diff = Diff(revision, tag.id, true, tag.revision, batch)
        }
    }

    @Test fun replacingTheSourceBetweenIdsCannotBeHiddenByTheNextId() {
        for (source in 0..2) for (deletions in listOf(false, true)) {
            val f = Fixture()
            val pin = f.revision
            var reads = 0
            f.lazyBatch(source, object : AbstractList<String>() {
                override val size = if (deletions) 2 else 3
                override fun get(index: Int): String {
                    reads++
                    f.revision = if (index == 0) Revision(f.tag) else pin
                    return listOf("a", "b", "keep")[index]
                }
            }, deletions)
            assertNull(f.handoff.index(builder))
            assertEquals(1, reads)
            f.revision = pin
            assertNull(f.handoff.index(writer))
        }
    }

    @Test fun lossDuringDeletionProbeStopsBeforeConsumingAnotherId() {
        for (source in 0..2) {
            val f = Fixture()
            var readable = true
            f.current = { readable }
            f.lazyBatch(source, object : List<String> by listOf("a", "b") {
                override fun iterator() = object : Iterator<String> {
                    private val ids = listOf("a", "b").iterator()
                    override fun hasNext() = ids.hasNext().also { if (it) readable = false }
                    override fun next() = ids.next().also { readable = true }
                }
            })
            assertNull(f.handoff.index(builder))
            assertEquals(false, readable)
            readable = true
            assertNull(f.handoff.index(writer))
        }
    }

    @Test fun malformedOrInterruptedDeletionCannotMaskALostBaseline() {
        val failures = listOf(null, IllegalStateException(), CancellationException(), InterruptedException())
        for (source in 0..2) for (failure in failures) {
            val f = Fixture()
            f.lazyBatch(source, object : AbstractList<String>() {
                override val size = 1
                override fun get(index: Int): String {
                    f.tag.revision.retire()
                    if (failure != null) throw failure
                    return "unknown"
                }
            })
            when (failure) {
                is CancellationException -> assertFailsWith<CancellationException> { f.handoff.index(builder) }
                is InterruptedException -> {
                    try {
                        assertFailsWith<InterruptedException> { f.handoff.index(builder) }
                        assertTrue(Thread.currentThread().isInterrupted)
                    } finally {
                        Thread.interrupted()
                    }
                }
                else -> assertNull(f.handoff.index(builder))
            }
            assertNull(f.handoff.index(writer))
        }
    }

    @Test fun writerCannotCombineLedgerRowsFromDifferentOccurrences() {
        val f = Fixture()
        val pin = f.revision
        val images = assertNotNull(f.ledger).rows
        f.ledger = Inventory(pin, object : AbstractList<Image>() {
            override val size = images.size
            override fun get(index: Int): Image {
                f.revision = if (index == 0) Revision() else pin
                return images[index]
            }
        })
        assertNull(f.handoff.index(writer))
        assertEquals(false, pin.active)
    }

    @Test fun losingTheBaselineDuringFailedEnrollmentAlsoRetiresTheCurrentPin() {
        for (throws in listOf(false, true)) {
            val f = Fixture()
            val handoff = Handoff(f.revision) {
                f.tag.revision.retire()
                if (throws) error("interrupted enrollment")
                null
            }
            assertNull(handoff.index(builder))
            assertNull(f.handoff.index(writer))
            assertTrue(f.reads.isEmpty())
        }
    }

    @Test fun losingTheBaselineSuppressesBuilderAtEachReadAndAtReturn() {
        for (at in 0..7) {
            val f = Fixture()
            f.current = {
                if (f.reads.size == at) f.tag.revision.retire()
                true
            }
            assertNull(f.handoff.index(builder))
            assertEquals(at, f.reads.size)
            assertNull(f.handoff.index(builder))
            assertEquals(at, f.reads.size)
        }
        val writerOnly = Fixture()
        writerOnly.tag.revision.retire()
        assertNull(writerOnly.handoff.index(builder))
        assertNotNull(writerOnly.handoff.index(writer))
    }

    @Test fun missingOrDuplicateEvidenceFailsEvenForAnExplicitlyEmptyKind() {
        for (kind in Kind.entries) {
            val args = if (kind.audience == Audience.WRITER) writer else builder
            val f = Fixture()
            for (source in listOf(f.expected, f.listed)) {
                val original = source.remove(kind)!!
                assertNull(f.handoff.index(args))
                source[kind] = Ids(f.revision, kind, listOf("repeat", "repeat"))
                assertNull(f.handoff.index(args))
                source[kind] = original
            }
        }
    }

    @Test fun missingExtraOrSubstitutedArtFailsAndPaperSourcesMustReconcile() {
        val f = Fixture()
        val original = f.listed.getValue(Kind.ART)
        val art = original.values
        for (ids in listOf(art.take(1), art + "e1-c", listOf("e1-a", "e1-c"), art + "e2-a")) {
            f.listed[Kind.ART] = Ids(f.revision, Kind.ART, ids)
            assertNull(f.handoff.index(writer))
        }
        f.listed[Kind.ART] = original
        for (ids in listOf(null, listOf("e1-c"), listOf("e1-a", "e1-a"))) {
            f.scans = ids?.let { Ids(f.revision, Kind.ART, it) }
            assertNull(f.handoff.index(writer))
        }
        f.scans = Ids(f.revision, Kind.ART, listOf("e1-a"))
        f.writing = Ids(f.revision, Kind.WRITING, listOf("w3"))
        assertNull(f.handoff.index(writer))
    }

    @Test fun everyArtSubsetComparedToLedgerEvenWhenBothListsAgree() {
        val f = Fixture()
        val candidates = listOf("e1-a", "e2-a", "e1-b", "e2-c")
        for (mask in 0 until 16) {
            val ids = candidates.filterIndexed { i, _ -> mask and (1 shl i) != 0 }
            f.expected[Kind.ART] = Ids(f.revision, Kind.ART, ids)
            f.listed[Kind.ART] = Ids(f.revision, Kind.ART, ids.reversed())
            assertEquals(mask == 3, f.handoff.index(writer) != null, "mask $mask")
        }
    }

    @Test fun validButWrongPaperSubsetsFailEvenAtTheSameCount() {
        val f = Fixture()
        for (scans in listOf(emptyList(), listOf("e1-a"), listOf("e2-a"))) {
            for (writing in listOf(emptyList(), listOf("w1"), listOf("w2"))) {
                f.scans = Ids(f.revision, Kind.ART, scans)
                f.writing = Ids(f.revision, Kind.WRITING, writing)
                val valid = scans == listOf("e1-a") && writing == listOf("w2")
                assertEquals(valid, f.handoff.index(writer) != null)
            }
        }
    }

    @Test fun paperScanMustBeMissingAndUsedAsAScanAndWritingMustBeListed() {
        val f = Fixture()
        for ((episode, id) in listOf(1 to "b", 2 to "a", 2 to "z")) {
            f.papers = Inventory(f.revision, listOf(OwedPaper(episode, "p", scan = id, writing = "w2")))
            f.scans = Ids(f.revision, Kind.ART, listOf("e$episode-$id"))
            assertNull(f.handoff.index(writer))
        }
        f.papers = Inventory(f.revision, listOf(OwedPaper(1, "p", writing = "w3")))
        f.scans = Ids(f.revision, Kind.ART, emptyList())
        f.writing = Ids(f.revision, Kind.WRITING, listOf("w3"))
        assertNull(f.handoff.index(writer))
    }

    @Test fun staleIncompleteOrAmbiguousInventoriesFail() {
        val f = Fixture()
        val ledger = assertNotNull(f.ledger)
        val papers = assertNotNull(f.papers)
        for (bad in listOf(
            null, Inventory(Revision(), ledger.rows),
            Inventory(f.revision, ledger.rows + Image(2, "a", Supply.PRESENT)),
            Inventory(f.revision, ledger.rows + Image(3, "a", Supply.PRESENT)),
            Inventory(f.revision, ledger.rows + Image(1, "../b", Supply.PRESENT)),
        )) {
            f.ledger = bad
            assertNull(f.handoff.index(writer))
        }
        f.ledger = ledger
        for (bad in listOf(
            null, Inventory(Revision(), papers.rows),
            Inventory(f.revision, papers.rows + OwedPaper(1, "p", scan = "a")),
            Inventory(f.revision, papers.rows + OwedPaper(2, "p", writing = "w2")),
            Inventory(f.revision, papers.rows + OwedPaper(1, "r")),
        )) {
            f.papers = bad
            assertNull(f.handoff.index(writer))
        }
    }

    @Test fun explicitEmptyInventoriesPassOnlyWithEmptyProjections() {
        val f = Fixture()
        f.ledger = Inventory(f.revision, emptyList())
        f.papers = Inventory(f.revision, emptyList())
        f.scans = Ids(f.revision, Kind.ART, emptyList())
        f.writing = Ids(f.revision, Kind.WRITING, emptyList())
        f.expected[Kind.ART] = Ids(f.revision, Kind.ART, emptyList())
        f.listed[Kind.ART] = Ids(f.revision, Kind.ART, emptyList())
        val index = assertNotNull(f.handoff.index(writer))
        assertEquals(0, index.counts[Kind.ART])
        assertEquals(2, index.counts[Kind.WRITING])
        f.papers = null
        assertNull(f.handoff.index(writer))
    }

    @Test fun oneOccurrenceOneKindAndCurrentAtEnd() {
        val f = Fixture()
        val kind = Kind.MODELS
        f.listed[kind] = Ids(Revision(), kind, emptyList())
        assertNull(f.handoff.index(writer))
        f.listed[kind] = Ids(f.revision, Kind.ANSWERS, emptyList())
        assertNull(f.handoff.index(writer))
        f.listed[kind] = f.expected.getValue(kind)
        f.current = { false }
        assertNull(f.handoff.index(writer))
        val other = Fixture()
        other.current = {
            other.revision = Revision()
            true
        }
        assertNull(other.handoff.index(builder))
    }

    @Test fun paceAndStoryboardsNeedSameNonemptyEpisodes() {
        val f = Fixture()
        for (kind in listOf(Kind.PACE, Kind.STORYBOARDS)) {
            f.listed[kind] = Ids(f.revision, kind, emptyList())
            f.expected[kind] = f.listed.getValue(kind)
            assertNull(f.handoff.index(writer))
        }
    }

    @Test fun noPathsAndNoUnknownAudience() {
        val unopened = Handoff(Revision()) { throw AssertionError() }
        for (args in listOf(emptyList(), listOf("writer"), listOf("--to", "other"), writer + "docs/file")) {
            assertNull(unopened.index(args))
        }
        val f = Fixture()
        val kind = Kind.MODELS
        for (id in listOf("", "../x", "x/y", "x\ny", "x".repeat(49))) {
            f.listed[kind] = Ids(f.revision, kind, listOf(id))
            f.expected[kind] = f.listed.getValue(kind)
            assertNull(f.handoff.index(writer))
        }
    }

    @Test fun unavailableOrThrowingSourcesYieldNothingAndCancellationPropagates() {
        assertNull(Handoff(Revision()) { null }.index(writer))
        val f = Fixture()
        f.current = { error("unavailable") }
        assertNull(f.handoff.index(writer))
        f.current = { true }
        assertNull(f.handoff.index(writer))
        val other = Fixture()
        other.current = { throw CancellationException() }
        assertFailsWith<CancellationException> { other.handoff.index(writer) }
    }

    @Test fun datedTargetsInPrivateSiblingNeedNoOutput() {
        val d = destination()
        val f = Fixture()
        assertNotNull(f.handoff.index(writer, d))
        val other = d.copy(target = d.build.resolve("handoff-builder-$day.zip"))
        assertNotNull(f.handoff.index(builder, other))
        for (dir in listOf(d.checkout, d.build)) Files.list(dir).use { assertEquals(0L, it.count()) }
    }

    @Test fun trackedAmbiguousAndMisdirectedPathsFailBeforeEnrollment() {
        val d = destination()
        val unopened = Handoff(Revision()) { throw AssertionError() }
        fun at(dir: Path) = d.copy(build = dir, target = dir.resolve(d.target.fileName))
        val link = Files.createSymbolicLink(d.build.resolveSibling("alias"), d.build)
        for (bad in listOf(
            d.copy(checkout = d.build.parent), at(d.checkout), at(d.build.parent),
            at(d.build.resolveSibling("missing")), at(link), at(d.checkout.resolve("../work-private")),
            at(Path.of("work-private")), d.copy(checkout = link),
            d.copy(target = d.checkout.resolve(d.target.fileName)), d.copy(day = day.plusDays(1)),
        )) assertNull(unopened.index(writer, bad))
        assertNull(unopened.index(builder, d))
        Files.createSymbolicLink(d.target, d.build.resolve("absent"))
        assertNull(unopened.index(writer, d))
    }

    @Test fun replacingBuildDuringCollectionDiscardsTheIndex() {
        val d = destination()
        val f = Fixture()
        var replaced = false
        f.current = {
            if (f.reads.isNotEmpty() && !replaced) {
                Files.move(d.build, d.build.resolveSibling("old"))
                Files.createDirectory(d.build)
                replaced = true
            }
            true
        }
        assertNull(f.handoff.index(writer, d))
        assertTrue(replaced)
    }

    @Test fun aLaterProbeCannotRestoreTheBuildAndHideItsReplacement() {
        val d = destination()
        val saved = d.build.resolveSibling("saved")
        val f = Fixture()
        var probes = 0
        f.current = {
            if (f.reads.isNotEmpty()) when (++probes) {
                1 -> {
                    Files.move(d.build, saved)
                    Files.createDirectory(d.build)
                }
                2 -> {
                    Files.delete(d.build)
                    Files.move(saved, d.build)
                }
            }
            true
        }
        assertNull(f.handoff.index(writer, d))
        assertEquals(1, probes)
        assertEquals(1, f.reads.size)
        assertNull(f.handoff.index(builder))
    }

    @Test fun targetAppearingInARevisionGetterStopsBeforeCurrentCanRemoveIt() {
        val d = destination()
        val f = Fixture()
        var first = true
        val input = object : Handoff.Inputs by f {
            override val revision: Revision
                get() {
                    if (first) Files.createSymbolicLink(d.target, d.build.resolve("absent"))
                    first = false
                    return f.revision
                }
            override fun current(): Boolean {
                Files.deleteIfExists(d.target)
                return true
            }
        }
        assertNull(Handoff(f.revision) { input }.index(writer, d))
        assertTrue(Files.isSymbolicLink(d.target))
        assertTrue(f.reads.isEmpty())
        assertNull(f.handoff.index(builder))
    }

    @Test fun checkoutLossDuringAbortedEnrollmentRetiresTheOccurrence() = abortedRead(enrolling = true)

    @Test fun checkoutLossDuringAbortedFinalDiffRetiresTheOccurrence() = abortedRead(enrolling = false)

    private fun abortedRead(enrolling: Boolean) {
        val d = destination().let { it.copy(target = it.build.resolve("handoff-builder-$day.zip")) }
        val saved = d.checkout.resolveSibling("saved")
        for (failure in listOf(null, IllegalStateException(), CancellationException(), InterruptedException())) {
            val f = Fixture()
            fun abort(): Nothing? {
                Files.move(d.checkout, saved)
                if (failure != null) throw failure
                return null
            }
            val input = object : Handoff.Inputs by f {
                override fun diff(): Diff? = abort()
            }
            val handoff = Handoff(f.revision) { if (enrolling) abort() else input }
            try {
                when (failure) {
                    is CancellationException ->
                        assertSame(failure, assertFailsWith<CancellationException> { handoff.index(builder, d) })
                    is InterruptedException -> {
                        assertSame(failure, assertFailsWith<InterruptedException> { handoff.index(builder, d) })
                        assertTrue(Thread.currentThread().isInterrupted)
                    }
                    else -> assertNull(handoff.index(builder, d))
                }
            } finally {
                Thread.interrupted()
                Files.move(saved, d.checkout)
            }
            assertEquals(if (enrolling) 0 else 6, f.reads.size)
            assertNull(f.handoff.index(writer))
        }
    }

    @Test fun independentPinAndPermanentRetirementGuardEveryRead() {
        val f = Fixture()
        assertNull(Handoff(Revision()) { f }.index(writer))
        assertTrue(f.reads.isEmpty())
        f.current = { f.reads.isEmpty() }
        assertNull(f.handoff.index(writer))
        assertEquals(1, f.reads.size)
        f.current = { true }
        assertNull(f.handoff.index(writer))
        assertEquals(1, f.reads.size)
    }

    @Test fun retirementAtLastCheckSuppressesEvenCompleteEvidence() {
        val f = Fixture()
        f.current = {
            if (f.reads.size == 7) f.revision.retire()
            true
        }
        assertNull(f.handoff.index(builder))
        assertEquals(7, f.reads.size)
    }

    @Test fun finalDiffCannotChangeAnEarlierDeletionThroughAnAlias() {
        val f = Fixture()
        val changed = listOf("a", "b")
        val removed = mutableListOf("a")
        f.scripts(changed, removed)
        val input = object : Handoff.Inputs by f {
            override fun diff(): Diff {
                removed[0] = "b"
                return Diff(revision, f.tag.id, true, f.tag.revision, f.changes(changed, removed = listOf("a")))
            }
        }
        assertNull(Handoff(f.revision) { input }.index(builder))
        assertEquals(false, f.revision.active)
    }

    @Test fun finalPaperListCannotRepurposeTheWritingInventory() {
        val f = Fixture()
        val shared = mutableListOf("w1", "w2")
        f.expected[Kind.WRITING] = Ids(f.revision, Kind.WRITING, shared)
        val input = object : Handoff.Inputs by f {
            override fun paperWriting(): Ids {
                shared.removeAt(0)
                return Ids(revision, Kind.WRITING, shared)
            }
        }
        assertNull(Handoff(f.revision) { input }.index(writer))
        assertEquals(false, f.revision.active)
    }

    @Test fun partialOrExcessIterationCannotConfirmAChangedScriptList() {
        for (reported in listOf(0, 2)) {
            val f = Fixture()
            val rows = object : List<String> by listOf("c1") {
                override val size = reported
            }
            f.expected[Kind.CHANGED_SCRIPTS] = f.changes(rows)
            assertNull(f.handoff.index(builder))
            assertEquals(1, f.reads.size)
            assertEquals(false, f.revision.active)
        }
    }

    @Test fun aLateDirectoryAliasStopsCollectionBeforeAnotherProbeCanRestoreIt() {
        val d = destination()
        val saved = d.build.resolveSibling("saved")
        val f = Fixture()
        var passes = 0
        val rows = object : List<String> by listOf("w2") {
            override fun iterator(): Iterator<String> {
                if (++passes == 2) {
                    Files.move(d.build, saved)
                    Files.createSymbolicLink(d.build, saved)
                }
                return listOf("w2").iterator()
            }
        }
        f.writing = Ids(f.revision, Kind.WRITING, rows)
        f.current = {
            if (Files.isSymbolicLink(d.build)) {
                Files.delete(d.build)
                Files.move(saved, d.build)
            }
            true
        }
        assertNull(f.handoff.index(writer, d))
        assertTrue(Files.isSymbolicLink(d.build))
        assertEquals(2, passes)
        assertNull(f.handoff.index(builder))
    }

    private class Check(val f: Fixture) : RevisionInputs {
        private val pass = listOf(CheckDraft.Finding(CheckDraft.Level.PASS, "OK"))
        var before: Any = f.tag.revision
        var after: Any = f.revision
        var broken = true
        var changing = false
        var nestedReads = 0
        var resolves = 0
        var witnessed = { true }
        var fail = false
        override val occurrence get() = after
        override val episodes = (1..2).map { CheckDraft.Episode("s1", it, 1L..3L) }
        override fun strictCompile() = if (fail) null else pass
        override fun doctor() = listOf(CheckDraft.Finding(CheckDraft.Level.WARN, "Other"))
        override fun campaign(seasons: Int) = CheckDraft.Campaign(seasons, emptyList(), pass)
        override fun art() = pass
        override fun sound() = pass
        override fun text() = pass
        override fun skills() = pass
        override fun current() = witnessed()
        override fun normalRoutes(episode: CheckDraft.Episode) = listOf(Route(2L, emptyList()))

        override fun resolve(tag: String): Pair<DiffSince.Revision, DiffSince.Revision> {
            resolves++
            val key = PinId("p")
            val ask = InteractionDef(
                Presentation.CARD, null, Resolution.COMMIT, "Q", null, listOf(OptionDef("A", pins = listOf(key))),
            )
            fun episode(n: Int, op: Op): DiffSince.Episode {
                val h = PackHeader(TitleId("demo"), SeasonId("s1"), n, "", StoryDate(2026, 1, 1), "")
                val pack = EpisodePack(h, listOf(op), if (n == 2) listOf(ask) else emptyList())
                return DiffSince.Episode(pack, emptyMap(), DiffSince.Script("c$n", "v1"))
            }
            val first = episode(1, Op.Grant(key))
            val reader = episode(2, Op.Ask(0))
            val base = DiffSince.Revision(listOf(first, reader), emptyMap(), emptyMap(), before, tag)
            val ops = object : AbstractList<Op>() {
                override val size = 1
                override fun get(index: Int): Op {
                    nestedReads++
                    return if (broken && (!changing || nestedReads > 1)) Op.Enter else Op.Grant(key)
                }
            }
            val now = first.copy(pack = first.pack.copy(ops = ops))
            return base to base.copy(episodes = listOf(now, reader), occurrence = after, tag = null)
        }

        fun review() = builderHandoff("demo", f.revision, { this }, { f })
    }

    private fun builderCheck(claim: Boolean = true): Check {
        val f = Fixture()
        f.scripts(emptyList(), emptyList())
        f.diff = Diff(f.revision, f.tag.id, claim, f.tag.revision, f.expected[Kind.CHANGED_SCRIPTS])
        return Check(f)
    }

    @Test fun zeroStatusCannotSuppressSignatureEvenWithoutChangedScripts() {
        val check = builderCheck(false)
        assertNull(check.review())
        assertEquals(1, check.resolves)
    }

    @Test fun bothKindsOfAdvisoryKeepTheirActualBreakState() {
        for (broken in listOf(true, false)) {
            val check = builderCheck(broken)
            check.broken = broken
            val index = assertNotNull(check.review())
            assertEquals(broken, index.seasonBreak)
            assertEquals(if (broken) "Season break, writer signature required" else null, index.signatureWarning)
            assertEquals(emptyList(), index.payloadScripts)
            assertEquals(1, check.resolves)
        }
    }

    @Test fun preflightFailureOrSubstituteOccurrenceBlocksCollection() {
        for (case in 0..2) {
            val check = builderCheck()
            when (case) {
                0 -> check.before = Revision()
                1 -> check.after = Revision(check.f.tag)
                else -> check.fail = true
            }
            assertNull(check.review())
            assertTrue(check.f.reads.isEmpty())
        }
    }

    @Test fun unanimousButUnrelatedChangesOrUnprovenDeletionsFail() {
        for (removed in listOf(null, emptyList(), listOf("c1"))) {
            val check = builderCheck()
            check.f.scripts(if (removed == null) emptyList() else listOf("c1"), removed)
            assertNull(check.review())
        }
    }

    @Test fun sameSizeAndTimestampEditAfterPreflightInvalidatesTheWitness() {
        val check = builderCheck()
        val path = scratch.newFile("source").toPath()
        Files.writeString(path, "a")
        val time = Files.getLastModifiedTime(path)
        val witnessed = Files.readAllBytes(path)
        check.witnessed = { Files.readAllBytes(path).contentEquals(witnessed) }
        check.f.current = {
            if (check.f.reads.size == 1) {
                Files.writeString(path, "b")
                Files.setLastModifiedTime(path, time)
            }
            true
        }
        assertNull(check.review())
        assertEquals(1, check.f.reads.size)
        assertEquals(time, Files.getLastModifiedTime(path))
        assertEquals(1L, Files.size(path))
        assertEquals(false, check.f.revision.active)
    }

    @Test fun builderAndDoctorShareOneCaptureAndOneValidationOfTheNestedOperations() {
        for (broken in listOf(true, false)) {
            val check = builderCheck(broken)
            check.broken = broken
            val index = assertNotNull(check.review())
            assertEquals(broken, index.seasonBreak)
            assertEquals(1, check.resolves)
            assertEquals(2, check.nestedReads)
        }
    }

    @Test fun aNestedChangeBetweenComparisonsCannotHideDoctorsSignatureWarning() {
        val check = builderCheck(false)
        check.changing = true
        assertNull(check.review())
    }
}
