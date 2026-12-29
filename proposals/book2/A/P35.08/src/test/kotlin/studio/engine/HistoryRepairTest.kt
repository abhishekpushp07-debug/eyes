package studio.engine

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import org.junit.Assert.*
import org.junit.Test
import studio.engine.session.HistoryRepair
import studio.engine.session.HistoryRepair.Closed
import studio.engine.session.HistoryRepair.Conversation
import studio.engine.session.HistoryRepair.Edition
import studio.engine.session.HistoryRepair.Installed
import studio.engine.session.HistoryRepair.Line
import studio.engine.session.HistoryRepair.Source
import studio.engine.session.HistoryRepair.Trace
import studio.engine.session.HistoryRepair.View
import studio.engine.session.SeasonFlow
import studio.engine.vm.Journal
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.Inventory
import studio.engine.world.PinState
import studio.engine.world.Replay
import studio.engine.world.SeasonChange
import studio.engine.world.SeasonFacts
import studio.engine.world.SeasonRoster
import studio.engine.world.SeasonRow
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId

private val key = EpisodeKey(TitleId("sample"), SeasonId("one"), 1)
private val left = Source(key, ThreadId("group"), "one")
private val right = Source(key, ThreadId("chat"), "two")
private val last = Source(key, left.thread, "three")
private val person = ContactId("reader")
private val a = PinId("A")
private val b = PinId("B")
private val pins = mapOf(a to left, b to right)
private val stubs = listOf(Closed(left.thread, "2001-02-03", "E1"), Closed(right.thread, "2001-02-03", "E1"))
private val recorded = Replay(987L, listOf(17, 28, 39))
private const val END = 0

// Fixture code 17 means the recorded first source and option 7. Each code checks both identity and edge.
private class Mini(
    version: Int,
    label: String,
    first: Map<Int, Int> = mapOf(7 to 2),
    middle: Map<Int, Int> = mapOf(8 to 3),
    end: Int = END,
    second: Source = right,
    episode: EpisodeKey = key,
) : Installed {
    private val lines = listOf(left, second, last).mapIndexed { i, source ->
        Line(source.copy(key = episode), "$label-${i + 1}")
    }
    private val routes = listOf(first.toSortedMap(), middle.toSortedMap(), sortedMapOf(9 to end))
    private val structure = lines.map { it.source } to routes
    private fun digest(value: Any) =
        MessageDigest.getInstance("SHA-256").digest(value.toString().toByteArray()).toHexString()
    override val edition = Edition(episode, version, digest(structure), digest(structure to lines))
    override fun find(source: Source) = lines.singleOrNull { it.source == source }
    override fun replay(record: Replay): Trace {
        assertEquals(recorded.seed, record.seed)
        var next = 1
        val prefix = mutableListOf<Line>()
        for (code in record.codes) {
            val line = lines.getOrNull(next - 1) ?: break
            val source = listOf(left, right, last).getOrNull(code / 10 - 1)
            if (line.source != source) break
            next = routes[next - 1][code % 10] ?: break
            prefix.add(line)
        }
        return Trace(prefix.size, next == END, prefix)
    }
}

private val original = Mini(1, "old")
private fun factsSnapshot(): SeasonFacts {
    val group = left.thread
    val roster = SeasonRoster(setOf(person), mapOf(group to listOf(person)), setOf(group))
    val base = checkNotNull(SeasonFacts.start(roster).getOrNull())
    val rows = listOf(
        SeasonRow(1, group, SeasonChange.Removed(person)),
        SeasonRow(2, group, SeasonChange.Named(person, "reader-2")),
        SeasonRow(3, group, SeasonChange.Presence(person, "away")),
    )
    return checkNotNull(base.afterEpisode(roster, rows, setOf(1, 2, 3)).getOrNull())
}

private fun Carry.bytes() = ByteArrayOutputStream().also { bytes ->
    DataOutputStream(bytes).use { out ->
        out.writeUTF(flag.value)
        out.writeInt(meter)
        out.writeInt(inventory.pins.size)
        for ((id, pin) in inventory.pins.entries.sortedBy { it.key.value }) {
            out.writeUTF(id.value)
            out.writeInt(pin.grantedSeq)
        }
    }
}.toByteArray()

private class Case {
    private val initial = SeasonFlow.Checkpoint(23, 11, SeasonFlow.Active(key, Journal(3)), emptyList())
    private val carry = Carry(FlagId("FOUND"), -3, Inventory(mapOf(a to PinState(1), b to PinState(2))))
    private val result = EpisodeResult(carry, 120, 712, recorded)
    private val bytes = carry.bytes()
    private val flow = SeasonFlow(initial, 2, { SeasonFlow.Pack.Ready }, { error("unexpected start") }) { _, _ -> }
    init {
        flow.finish(SeasonFlow.Finish(initial, SeasonFlow.Stored(key, result, factsSnapshot())))
    }
    private val before = flow.checkpoint
    val stored = before.results.single()
    val repair = HistoryRepair(stored, original.edition, stubs, pins)

    fun update(current: Installed?, vararg others: Installed): View {
        val view = repair.update(current, others.toList())
        assertSame(before, flow.checkpoint)
        val row = flow.checkpoint.results.single()
        assertSame(result, row.result)
        assertEquals(987L, row.result.replay.seed)
        assertEquals(listOf(17, 28, 39), row.result.replay.codes)
        assertArrayEquals(bytes, row.result.carry.bytes())
        assertEquals(factsSnapshot(), row.facts)
        assertEquals(setOf(a, b), view.held)
        assertNull(view.open(PinId("NeverEarned")))
        return view
    }
}

private fun View.expect(source: Installed, label: String) {
    assertEquals(listOf(
        Conversation(left.thread, source.edition, listOf(Line(left, "$label-1"), Line(last, "$label-3"))),
        Conversation(right.thread, source.edition, listOf(Line(right, "$label-2"))),
    ), threads)
}

internal class HistoryRepairTest {
    @Test fun wordingOnlyUsesNewWordsAndPinsWithoutChangingCommittedBytes() {
        val c = Case()
        val revised = Mini(2, "fixed")
        val h = c.update(revised, original)
        assertTrue(h.sameStructure)
        assertNotEquals(original.edition.contentHash, revised.edition.contentHash)
        assertEquals(3, h.cleanCodes)
        h.expect(revised, "fixed")
        assertEquals(Line(left, "fixed-1"), h.open(a))
        assertEquals(Line(right, "fixed-2"), h.open(b))
        assertEquals(revised.edition, c.repair.lastFit)
    }

    @Test fun unusedNewBranchStillReplaysToTheEnd() {
        val c = Case()
        val revised = Mini(3, "branch", first = mapOf(6 to END, 7 to 2))
        val h = c.update(revised)
        assertFalse(h.sameStructure)
        assertEquals(3, h.cleanCodes)
        h.expect(revised, "branch")
        assertEquals(revised.edition, c.repair.lastFit)
    }

    @Test fun divergenceUsesExactLastFitWithoutMixingPrefixOrEarlierInstalledText() {
        val c = Case()
        val clean = Mini(3, "fitted", first = mapOf(6 to END, 7 to 2))
        c.update(clean)
        val changed = Mini(4, "new", middle = mapOf(1 to 3))
        val h = c.update(changed, original, clean)
        assertFalse(h.sameStructure)
        assertEquals(1, h.cleanCodes)
        h.expect(clean, "fitted")
        assertEquals(clean.edition, c.repair.lastFit)
        assertEquals(Line(right, "new-2"), h.open(b))
    }

    @Test fun absentFitClosesBothThreadsAndRejectsMovedOrForeignSources() {
        val c = Case()
        val changed = Mini(4, "shift", second = right.copy(thread = ThreadId("moved")))
        val h = c.update(
            changed,
            Mini(5, "other", episode = key.copy(title = TitleId("other"))),
            Mini(6, "other", episode = key.copy(season = SeasonId("other"))),
            Mini(7, "other", episode = key.copy(episode = 2)),
        )
        assertFalse(h.sameStructure)
        assertEquals(1, h.cleanCodes)
        assertEquals(stubs, h.threads)
        assertEquals(Line(left, "shift-1"), h.open(a))
        assertNull(h.open(b))
        assertEquals(original.edition, c.repair.lastFit)
    }

    @Test fun earlierEditionMaySupplyPinButCannotSubstituteForMissingLastFit() {
        val c = Case()
        val clean = Mini(2, "fitted")
        c.update(clean)
        val changed = Mini(3, "shift", second = right.copy(id = "other"))
        val h = c.update(changed, original)
        assertEquals(stubs, h.threads)
        assertEquals(Line(right, "old-2"), h.open(b))
        assertEquals(clean.edition, c.repair.lastFit)
    }

    @Test fun sameRevisionAndStructureWithOtherWordsCannotSupplyHistory() {
        val c = Case()
        val alias = Mini(1, "other")
        assertEquals(original.edition.structureHash, alias.edition.structureHash)
        val h = c.update(Mini(5, "changed", first = mapOf(1 to 2)), alias)
        assertEquals(0, h.cleanCodes)
        assertEquals(stubs, h.threads)
        assertEquals(original.edition, c.repair.lastFit)
    }

    @Test fun prematureEndAndUnansweredExtraStepBothDiverge() {
        val c = Case()
        val short = c.update(Mini(6, "short", first = mapOf(7 to END)))
        assertEquals(1, short.cleanCodes)
        assertEquals(stubs, short.threads)
        val extra = c.update(Mini(7, "extra", end = 2))
        assertEquals(3, extra.cleanCodes)
        assertEquals(stubs, extra.threads)
        assertEquals(original.edition, c.repair.lastFit)
    }

    @Test fun restoredInstallationAndLaterCleanEditRecoverFromStub() {
        val c = Case()
        val broken = Mini(8, "changed", first = mapOf(7 to 3))
        assertEquals(stubs, c.update(broken).threads)
        c.update(broken, original).expect(original, "old")
        val repaired = Mini(9, "amended")
        c.update(repaired).expect(repaired, "amended")
        assertEquals(repaired.edition, c.repair.lastFit)
    }

    @Test fun conflictsAtNewestPinRevisionStayUnresolvedInBothOrders() {
        val c = Case()
        val current = Mini(4, "moved", second = right.copy(id = "different"))
        val rows = arrayOf(Mini(3, "A"), Mini(2, "older"), Mini(3, "B"))
        assertNull(c.update(current, *rows).open(b))
        assertNull(c.update(current, *rows.reversedArray()).open(b))
        assertEquals(Line(right, "A-2"), c.update(current, rows[0], rows[1]).open(b))
    }

    @Test fun missingCurrentAndStalePriorRecheckNeverExposeIncompleteHistory() {
        val c = Case()
        val unavailable = c.update(null)
        assertNull(unavailable.open(a))
        assertEquals(stubs, unavailable.threads)
        c.update(null, original).expect(original, "old")
        val incomplete = object : Installed by original {
            override fun replay(record: Replay) = Trace(3, false, listOf(Line(left, "partial")))
        }
        assertEquals(stubs, c.update(incomplete, incomplete).threads)
    }

    @Test fun exactPriorPinBeatsMoreRecentUnrelatedInstalledVersions() {
        val c = Case()
        val shifted = Mini(4, "shifted", second = right.copy(id = "different"))
        val h = c.update(shifted, Mini(3, "other"), original)
        h.expect(original, "old")
        assertEquals(Line(right, "old-2"), h.open(b))
    }

    @Test fun inputMetadataCannotAddUnearnedPinsOrRedirectHeldOnesAfterConstruction() {
        val stored = Case().stored
        assertThrows(IllegalArgumentException::class.java) {
            HistoryRepair(stored, original.edition, stubs, mapOf(PinId("Fake") to left))
        }
        assertThrows(IllegalArgumentException::class.java) {
            HistoryRepair(stored, original.edition, stubs, mapOf(a to left.copy(thread = ThreadId("other"))))
        }
        val mapping = pins.toMutableMap()
        val endings = stubs.toMutableList()
        val repair = HistoryRepair(stored, original.edition, endings, mapping)
        mapping[a] = last
        endings.clear()
        assertEquals(Line(left, "old-1"), repair.update(original).open(a))
        assertEquals(stubs, repair.update(null).threads)
    }

    @Test fun duplicatePriorClaimsMustAgreeOnBothTranscriptAndPin() {
        val c = Case()
        val conflicting = object : Installed by Mini(1, "alias") {
            override val edition = original.edition
        }
        val editions = arrayOf(original, conflicting)
        for (order in listOf(editions, editions.reversedArray())) {
            val h = c.update(null, *order)
            assertEquals(stubs, h.threads)
            assertNull(h.open(b))
        }
        c.update(null, original, original).expect(original, "old")
    }

    @Test fun crossedThreadAndRedirectedPinCannotLeakEvenAfterReportedSuccess() {
        val c = Case()
        val changed = object : Installed by original {
            override fun replay(record: Replay) = Trace(3, true, listOf(
                Line(left, "old-1"), Line(right, "old-2"), Line(last.copy(thread = ThreadId("unknown")), "off-route")
            ))
            override fun find(source: Source) = if (source == right) Line(last, "off-route") else original.find(source)
        }
        val h = c.update(changed)
        assertEquals(stubs, h.threads)
        assertNull(h.open(b))
    }
}
