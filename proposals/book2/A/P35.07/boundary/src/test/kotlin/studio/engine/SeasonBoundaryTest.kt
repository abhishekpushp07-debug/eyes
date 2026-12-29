package studio.engine

import java.io.IOException
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Assert.*
import org.junit.Test
import studio.engine.session.EpisodeHandover
import studio.engine.session.Next
import studio.engine.session.NoNextReason
import studio.engine.session.SeasonBoundary
import studio.engine.session.SeasonFlow.Active
import studio.engine.session.SeasonFlow.Checkpoint
import studio.engine.session.SeasonFlow.Pack
import studio.engine.session.SeasonFlow.Stored
import studio.engine.vm.Journal
import studio.engine.world.*
import studio.kernel.*
import studio.script.model.ir.Presentation

internal class SeasonBoundaryTest {
    private val one = EpisodeKey(TitleId("sample"), SeasonId("season"), 1)
    private val two = one.copy(episode = 2)
    private val member = ContactId("member")
    private val group = ThreadId("group")
    private val roster = SeasonRoster(setOf(member), mapOf(group to listOf(member)), setOf(group))
    private val removal = SeasonRow(1, group, SeasonChange.Removed(member))
    private val carry = Carry(
        flags = persistentSetOf(FlagId("KEPT")),
        inventory = Inventory(
            persistentMapOf(PinId("pin") to PinState(2)),
            persistentSetOf(PlayerPin(group, 1, 1)),
        ),
        meters = persistentMapOf(MeterId("trust") to -2),
        cards = persistentSetOf(CardKey(CardId("item"), 1)),
        counters = Stats(inputs = 7, proofsRight = 1, pinsHeld = 1),
        patience = persistentMapOf(member to 0, ContactId("other") to 3),
    )
    private val answer = InteractionRecord(1, Presentation.REPLY, AttemptState.RESOLVED, 1, 0, persistentListOf(), 0)
    private val result = EpisodeResult(
        carry, Stats(choices = 1), persistentListOf(answer), 42L, 871L, Replay(41L, persistentListOf(-1, 0)),
    )
    private val fresh = carry.copy(patience = persistentMapOf())
    private val facts = checkNotNull(SeasonFacts.start(roster).getOrNull())
    private val legacy = Stored(one, result, facts)
    private var saved = Checkpoint(19, 3, Active(one, Journal(2)), emptyList())
    private var pack = Pack.Ready
    private var lookups = 0
    private var writes = 0
    private val openings = mutableListOf<Next.Episode>()

    private fun restore(count: Int = 2, afterWrite: () -> Unit = {}) = SeasonBoundary(
        saved, count, roster,
        {
            check(saved.between)
            lookups++
            pack
        },
        {
            openings.add(it)
            World(it.key, it.carry, it.facts)
        },
    ) { old, updated ->
        check(saved === old)
        check(old.selection == updated.selection && old.revision + 1 == updated.revision)
        writes++
        saved = updated
        afterWrite()
    }

    @Test fun finishClearsOnlyPatienceBeforeTheFirstWrite() {
        val initial = saved
        val writer = restore {
            assertTrue(saved.between)
            assertEquals(result.copy(carry = fresh), saved.results.single().result)
            assertEquals(0, lookups)
        }
        val next = writer.finish(initial, one, result, listOf(removal), emptySet()).getOrNull()
        assertEquals(Next.Episode(two, fresh, facts), next)
        assertEquals(1, writes)
        assertSame(saved, writer.checkpoint)
        assertSame(result.replay, saved.results.single().result.replay)
        assertEquals(2, result.carry.patience.size)
        assertEquals(2, initial.current?.journal?.events)
    }

    @Test fun legacyRestoreClearsOnlyTheOpeningViewAndPreservesTheExpectedRevision() {
        saved = Checkpoint(19, 9, null, listOf(legacy))
        val observed = saved
        val writer = restore()
        assertSame(observed, writer.checkpoint)
        assertEquals(Next.Episode(two, fresh, facts), writer.next())
        assertEquals(EpisodeHandover.Available(two), writer.handover())
        assertEquals(0, writes)
        assertEquals(World(two, fresh, facts), writer.start(observed, two))
        assertEquals(listOf(Next.Episode(two, fresh, facts)), openings)
        assertSame(legacy, saved.results.single())
        assertEquals(2, observed.results.single().result.carry.patience.size)
        assertEquals(1, writes)
    }

    @Test fun allSixEpisodeRevealMasksKeepOnlyVisibleChangesAcrossRestores() {
        for (mask in 0 until 64) {
            saved = Checkpoint(mask + 1L, 0L, Active(one, Journal()), emptyList())
            var present = true
            for (n in 1..6) {
                val key = one.copy(episode = n)
                val visible = mask and (1 shl (n - 1)) != 0
                val revealed = if (visible) setOf(1) else emptySet()
                val change = if (n % 2 == 1) removal else SeasonRow(1, group, SeasonChange.Joined(member))
                if (visible) present = n % 2 == 0
                val hidden = SeasonRow(2, group, SeasonChange.Named(member, "hidden"))
                val next = restore(6).finish(saved, key, result, listOf(hidden, change), revealed).getOrNull()
                val record = saved.results.last()
                assertTrue(record.result.carry.patience.isEmpty())
                assertTrue(record.facts.names.isEmpty())
                assertEquals(present, member in record.facts.members.getValue(group))
                val restored = restore(6)
                assertEquals(next, restored.next())
                if (n == 6) {
                    assertEquals(Next.None(NoNextReason.SeasonComplete), next)
                    assertSame(EpisodeHandover.SeasonComplete, restored.handover())
                } else {
                    val opened = checkNotNull(restored.start(saved, key.copy(episode = n + 1)))
                    assertSame(record.facts, opened.facts)
                    assertEquals(fresh, opened.carried)
                }
            }
        }
        assertEquals(64 * 11, writes)
    }

    @Test fun missingAndTooNewPacksCannotBypassResetOnReinstall() {
        pack = Pack.Missing
        val writer = restore()
        val next = writer.finish(saved, one, result, listOf(removal), setOf(1)).getOrNull()
        assertEquals(Next.None(NoNextReason.PackMissing), next)
        assertEquals(EpisodeHandover.PackMissing(two), writer.handover())
        val between = saved
        pack = Pack.TooNew
        val restored = restore()
        assertNull(restored.start(between, two))
        assertEquals(Next.None(NoNextReason.EngineTooOld), restored.next())
        assertTrue(openings.isEmpty())
        assertSame(between, saved)
        pack = Pack.Ready
        val opened = checkNotNull(restored.start(between, two))
        assertTrue(opened.carried.patience.isEmpty())
        assertTrue(opened.facts.members.getValue(group).isEmpty())
        assertEquals(2, writes)
    }

    @Test fun ambiguousMissingAndUnknownRevealsLeaveTheActiveJournalRetryable() {
        val initial = saved
        val writer = restore()
        val unknown = SeasonRow(1, ThreadId("unknown"))
        for (rows in listOf(emptyList(), listOf(removal, removal), listOf(unknown))) {
            val failure = writer.finish(initial, one, result, rows, setOf(1))
            assertTrue(failure is Outcome.Err)
            assertEquals(ProblemCode.ENGINE_INVARIANT, failure.problemsOrEmpty().single().code)
            assertSame(initial, saved)
        }
        assertEquals(0, writes)
        assertEquals(0, lookups)
        assertTrue(writer.finish(initial, one, result, listOf(removal), setOf(1)) is Outcome.Ok)
        assertEquals(1, writes)
    }

    @Test fun crossedCheckpointOrEpisodeCannotReadTheRouteOrWrite() {
        val writer = restore()
        val twin = Checkpoint(saved.selection, saved.revision, saved.current, saved.results)
        val rows = Iterable<SeasonRow> { error("stale input touched") }
        for ((source, key) in listOf(twin to one, saved to two, saved to one.copy(title = TitleId("other")))) {
            assertThrows(IllegalArgumentException::class.java) {
                writer.finish(source, key, result, rows, emptySet())
            }
        }
        assertEquals(0, writes)
    }

    @Test fun restoredOrConsumedObservationCannotStartAgain() {
        val writer = restore()
        writer.finish(saved, one, result, emptyList(), emptySet())
        val observed = saved
        saved = Checkpoint(observed.selection, observed.revision, null, observed.results)
        val current = restore()
        assertNull(current.start(observed, two))
        assertNull(current.start(saved, one))
        assertTrue(openings.isEmpty())
        val exact = saved
        assertNotNull(current.start(exact, two))
        assertNull(current.start(exact, two))
        assertEquals(1, openings.size)
    }

    @Test fun nestedFinishDuringEvidenceReadCannotCommitASecondRoute() {
        val writer = restore()
        val rows = Iterable {
            assertThrows(IllegalStateException::class.java) {
                writer.finish(saved, one, result, emptyList(), emptySet())
            }
            listOf(removal).iterator()
        }
        writer.finish(saved, one, result, rows, setOf(1))
        assertEquals(1, writes)
        assertTrue(saved.results.single().facts.members.getValue(group).isEmpty())
    }

    @Test fun failedTraversalDoesNotPoisonTheWriterOrTouchStorage() {
        val writer = restore()
        val rows = Iterable<SeasonRow> { throw IOException("unavailable") }
        assertThrows(IOException::class.java) { writer.finish(saved, one, result, rows, setOf(1)) }
        assertEquals(0, writes)
        val clean = result.copy(carry = fresh)
        writer.finish(saved, one, clean, emptyList(), emptySet())
        assertSame(clean, saved.results.single().result)
    }

    @Test fun lostCommitReplyRetiresTheWriterUntilCheckedRestore() {
        val writer = restore { throw IOException("reply lost") }
        assertThrows(IOException::class.java) { writer.finish(saved, one, result, emptyList(), emptySet()) }
        assertEquals(0, lookups)
        assertThrows(IllegalStateException::class.java) { writer.next() }
        assertThrows(IllegalStateException::class.java) { writer.handover() }
        assertThrows(IllegalStateException::class.java) { writer.start(saved, two) }
        assertEquals(Next.Episode(two, fresh, facts), restore().next())
        assertEquals(1, writes)
    }
}
