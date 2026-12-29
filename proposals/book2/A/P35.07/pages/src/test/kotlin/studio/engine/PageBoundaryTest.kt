package studio.engine

import java.io.IOException
import kotlinx.collections.immutable.*
import org.junit.Assert.*
import org.junit.Test
import studio.engine.session.*
import studio.engine.session.HistoryRepair.*
import studio.engine.session.PageBoundary.Evidence
import studio.engine.session.PageBoundary.Snapshot
import studio.engine.session.SeasonFlow.*
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.*
import studio.script.model.ir.*

internal class PageBoundaryTest {
    private val one = EpisodeKey(TitleId("sample"), SeasonId("season"), 1)
    private val two = one.copy(episode = 2)
    private val roster = SeasonRoster(emptySet(), emptyMap(), emptySet())
    private val facts = checkNotNull(SeasonFacts.start(roster).getOrNull())
    private val carry = Carry(patience = persistentMapOf(ContactId("sample") to 1))
    private val result = EpisodeResult(carry, Stats(), replay = Replay(9L, persistentListOf(2, 1)))
    private val legacy = Stored(one, result, facts)
    private val old = Checkpoint(5, 8, null, listOf(legacy))
    private val date = StoryDate(2000, 1, 1)
    private val header = PackHeader(one.title, one.season, 1, "", date, "", contentHash = "original")
    private val printed = PageDef(
        listOf(listOf(PagePart.Text("A "), PagePart.Blank("hidden")), listOf(PagePart.Blank("hidden"))),
        listOf("unused", "unknown", "mine"),
    )
    private val entry = PageResult(0, 2, persistentListOf(2, 1))
    private val ended = World(one, carry, facts, persistentMapOf(0 to entry), Status.ENDED, result)
    private var saved = checkNotNull(Snapshot.restore(Checkpoint(5, 7, Active(one, Journal()), emptyList())) {
        error("nothing finished")
    })
    private var writes = 0
    private var openings = 0

    private fun evidence(
        source: Checkpoint = saved.checkpoint,
        record: EpisodeResult = result,
        world: World = ended,
        edition: PackHeader = header,
        consumed: Int = 2,
        committed: Set<Int> = setOf(0),
        pages: List<PageDef> = listOf(printed),
    ) = Evidence(source, record, "original", consumed, committed, EpisodePack(edition, emptyList(), pages = pages), world)

    private fun session(after: () -> Unit = {}) = PageBoundary(saved, 2, roster, { Pack.Ready }, {
        openings++
        World(it.key, it.carry, it.facts)
    }) { prior, next ->
        assertSame(saved, prior)
        saved = next
        writes++
        after()
    }

    @Test fun signedOnlyInTheSameWriteAndExplicitStartKeepsIt() {
        val session = session()
        val outcome = session.finish(result, evidence(), emptyList(), emptySet())
        assertEquals(Next.Episode(two, Carry(), facts), outcome.getOrNull())
        val page = saved.pages.single()
        assertEquals("A mine\nunknown", page.text)
        assertEquals(listOf("mine", "unknown"), page.bank)
        assertEquals(page.bank, page.written)
        assertEquals(date, page.date)
        assertTrue(saved.checkpoint.between)
        assertSame(result.replay, saved.checkpoint.results.single().result.replay)
        assertEquals(EpisodeHandover.Available(two), session.handover())
        assertEquals(1, writes)
        assertEquals(0, openings)
        val observed = saved
        assertEquals(Carry(), session.start(observed, two)?.carried)
        assertSame(page, saved.pages.single())
        assertNull(session.start(observed, two))
        assertEquals(2, writes)
        assertEquals(1, openings)
    }

    @Test fun correctedHistoryAndDivergentStubCannotRewriteLegacyHandwriting() {
        saved = checkNotNull(Snapshot.restore(old) { evidence(old) })
        val thread = ThreadId("group")
        val source = Source(one, thread, "line")
        val original = Edition(one, 1, "same", "original")
        val corrected = Line(source, "updated")
        val stub = Closed(thread, date.format(), "end")
        val repair = HistoryRepair(legacy, original, listOf(stub), emptyMap())
        val installed = object : Installed {
            override val edition = original.copy(version = 2, contentHash = "changed")
            override fun replay(record: Replay): Trace {
                assertSame(result.replay, record)
                return Trace(record.codes.size, true, listOf(corrected))
            }
            override fun find(source: Source) = corrected
        }
        val view = repair.update(installed)
        assertTrue(view.sameStructure)
        assertEquals(corrected, (view.threads.single() as Conversation).lines.single())
        val incompatible = object : Installed by installed {
            override val edition = original.copy(version = 3, structureHash = "different", contentHash = "broken")
            override fun replay(record: Replay) = Trace(1, false, listOf(corrected))
        }
        assertEquals(stub, repair.update(incompatible).threads.single())
        assertEquals("A mine\nunknown", saved.pages.single().text)
        assertSame(old, saved.checkpoint)
        assertSame(legacy, old.results.single())
        assertEquals(1, result.carry.patience.size)
        assertEquals(0, openings)
        assertEquals(0, writes)
    }

    @Test fun verifiedEmptyEpisodeAndMissingOriginalAreDifferent() {
        val empty = ended.copy(pages = persistentMapOf())
        assertNull(Snapshot.restore(old) { null })
        assertNull(Snapshot.restore(old) { evidence(old, world = empty) })
        val verified = Snapshot.restore(old) { evidence(old, world = empty, committed = emptySet()) }
        assertTrue(checkNotNull(verified).pages.isEmpty())
    }

    @Test fun restoreRefusesChangedEditionStaleIdentityAndPartialReplay() {
        val twin = Checkpoint(old.selection, old.revision, null, old.results)
        for (bad in listOf(
            evidence(twin), evidence(old, result.copy()), evidence(old, edition = header.copy(contentHash = "changed")),
            evidence(old, edition = header.copy(title = TitleId("wrong"))), evidence(old, consumed = 1),
            evidence(old, world = ended.copy(episode = two)), evidence(old, world = ended.copy(status = Status.RUNNING)),
            evidence(old, world = ended.copy(result = null)), evidence(old, committed = emptySet()),
        )) assertNull(Snapshot.restore(old) { bad })
        assertSame(result, old.results.single().result)
    }

    @Test fun mismatchedOutcomeOrInvalidPageTotalsCannotRehydrate() {
        for (bad in listOf(
            result.copy(replay = result.replay.copy(seed = 0L)), result.copy(stats = Stats(inputs = 1)),
            result.copy(carry = carry.copy(flags = persistentSetOf(FlagId("OTHER")))),
        )) assertNull(Snapshot.restore(old) { evidence(old, world = ended.copy(result = bad)) })
        for (bad in listOf(entry.copy(total = 3), entry.copy(correct = -1), entry.copy(correct = 3))) {
            assertNull(Snapshot.restore(old) { evidence(old, world = ended.copy(pages = persistentMapOf(0 to bad))) })
        }
        val terminal = ended.copy(result = result.copy(replay = Replay()))
        assertNotNull(Snapshot.restore(old) { evidence(old, world = terminal) })
    }

    @Test fun invalidWordOrIncompletePageRejectsWholeBatchBeforeWrite() {
        val session = session()
        for (values in listOf(listOf(1), listOf(0, 1, 2), listOf(1, -1), listOf(3, 1), emptyList())) {
            val broken = entry.copy(values = values.toPersistentList())
            val world = ended.copy(pages = persistentMapOf(0 to broken, 1 to entry))
            val proof = evidence(world = world, committed = setOf(0, 1), pages = listOf(printed, printed))
            assertTrue(session.finish(result, proof, emptyList(), emptySet()) is Outcome.Err)
        }
        assertEquals(0, writes)
        assertTrue(saved.pages.isEmpty())
        assertTrue(session.finish(result, evidence(), emptyList(), emptySet()) is Outcome.Ok)
        assertEquals(1, writes)
    }

    @Test fun failedFactsAndLostAcknowledgementNeverPublishAPartialPage() {
        val writer = session { throw IOException("lost") }
        assertTrue(writer.finish(result, evidence(), emptyList(), setOf(1)) is Outcome.Err)
        assertEquals(0, writes)
        assertThrows(IOException::class.java) { writer.finish(result, evidence(), emptyList(), emptySet()) }
        assertThrows(IllegalStateException::class.java) { writer.snapshot }
        assertThrows(IllegalStateException::class.java) { writer.handover() }
        assertEquals("A mine\nunknown", session().snapshot.pages.single().text)
        assertEquals(1, writes)
        assertEquals(0, openings)
    }

    @Test fun repeatedNumbersStayScopedAndOldSnapshotCannotStart() {
        saved = checkNotNull(Snapshot.restore(old) { evidence(old) })
        val writer = session()
        val twin = checkNotNull(Snapshot.restore(old) { evidence(old) })
        assertNull(writer.start(twin, two))
        assertNotNull(writer.start(saved, two))
        val second = evidence(world = ended.copy(episode = two), edition = header.copy(episode = 2))
        val next = writer.finish(result, second, emptyList(), emptySet()).getOrNull()
        assertEquals(Next.None(NoNextReason.SeasonComplete), next)
        assertEquals(listOf(two to 0, one to 0), saved.pages.map { it.episode to it.number })
        assertSame(legacy, saved.checkpoint.results.first())
        assertEquals(2, writes)
    }
}
