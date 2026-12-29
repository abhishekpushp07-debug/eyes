package studio.engine

import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.director.RevealedWorld
import studio.engine.query.ThreadBirth.Position
import studio.engine.query.ThreadBirth.Reveal
import studio.engine.query.ThreadBirth.Row
import studio.engine.query.ThreadDelivery
import studio.engine.query.restoreThreadDelivery
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.ThreadState
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.SeasonId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext.InScene
import studio.script.model.ir.OpContext.InThread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Bare JVM fixture for the pinned world's episode, thread and timeline fields. */
internal class ThreadRestoreTest {
    private val room = ThreadId("room")
    private val peer = ThreadId("peer")
    private val seeded = ThreadId("seeded")
    private val archived = ThreadId("archived")
    private val sender = ContactId("member")
    private val birth = Reveal(Position(3, 2), room, peer)
    private val message = Notice(InThread(room), sender, "sample", NoticeKind.GROUP, 2)
    private val earlier = listOf(
        Reveal(Position(1, -1), seeded),
        Reveal(Position(1, 8), archived),
        Reveal(Position(2, 4), room),
    )

    private fun bubble(seq: Int) = Item.Bubble(seq, null, sender, Body.Text("item $seq"))

    private val world = World(
        episode = EpisodeKey(TitleId("sample"), SeasonId("s1"), 3),
        threads = mapOf(
            room to ThreadState(listOf(bubble(1), bubble(5))),
            peer to ThreadState(listOf(bubble(2), bubble(4))),
            seeded to ThreadState(listOf(bubble(-1), bubble(6))),
            ThreadId("empty") to ThreadState(),
        ),
        timelines = mapOf(InScene to listOf(bubble(3))),
        seq = 6,
    )

    private fun view(seq: Int) = RevealedWorld(world, seq)
    private fun <T> Outcome<T>.ok() = assertIs<Outcome.Ok<T>>(this).value

    @Test fun rewindHidesPendingRowsAndTheFirstCommitAloneIsFresh() {
        val before = view(1).restoreThreadDelivery(earlier).ok()
        assertEquals(listOf(room, archived, seeded), before.rows.map { it.id })
        var saved = emptyList<Reveal>()
        assertTrue(before.dispatch(birth, message, { saved = it; true }) { rows, notice ->
            assertEquals(Row(peer, birth.at, birth.at, true), rows.first())
            assertEquals(message.copy(context = InThread(peer), kind = NoticeKind.MESSAGE), notice)
        }.ok())
        val restored = view(2).restoreThreadDelivery(earlier, saved.last()).ok()
        assertEquals(before.rows, restored.rows)
        assertEquals(ThreadDelivery.resume(saved).ok().rows, restored.rows)
        assertFalse(restored.dispatch(birth, message, { error("saved twice") }) { _, _ -> error("replayed") }.ok())
        assertTrue(view(1).restoreThreadDelivery(earlier).ok().rows.none { it.id == peer })
    }

    @Test fun eachVisiblePrefixMatchesTheSameCommittedHistory() {
        val events = listOf(
            Reveal(Position(3, 1), room), birth, Reveal(Position(3, 3)),
            Reveal(Position(3, 4), peer), Reveal(Position(3, 5), room), Reveal(Position(3, 6), seeded),
        )
        for (cut in 0..events.size) {
            val history = earlier + events.take(cut)
            val expected = ThreadDelivery.resume(history).ok().rows
            val restored = view(cut).restoreThreadDelivery(earlier.reversed()).ok()
            assertEquals(expected, restored.rows)
            assertTrue(restored.rows.none { it.fresh })
        }
    }

    @Test fun aRepeatedSeedDoesNotOverwriteItsPastLiveActivity() {
        val prior = earlier + Reveal(Position(2, 9), seeded)
        val current = view(0).restoreThreadDelivery(prior).ok()
        assertEquals(listOf(seeded, room, archived), current.rows.map { it.id })
        assertEquals(Row(seeded, Position(1, -1), Position(2, 9)), current.rows.first())
        val withLiveItem = view(6).restoreThreadDelivery(prior).ok()
        assertEquals(Row(seeded, Position(1, -1), Position(3, 6)), withLiveItem.rows.first())
    }

    @Test fun sceneCursorRejectsStaleDeliveryWithoutCreatingARow() {
        val restored = view(3).restoreThreadDelivery(earlier).ok()
        val scene = Reveal(Position(3, 3))
        assertFalse(restored.dispatch(scene, null, { error("saved") }) { _, _ -> error("published") }.ok())
        assertIs<Outcome.Err>(restored.dispatch(birth, message, { false }) { _, _ -> error("stale") })
        assertTrue(restored.dispatch(Reveal(Position(3, 4), peer), null, { true }) { rows, notice ->
            assertEquals(Row(peer, birth.at, Position(3, 4)), rows.first())
            assertNull(notice)
        }.ok())
    }

    @Test fun restoreRejectsWrongCursorPositionAndDestination() {
        assertIs<Outcome.Err>(view(1).restoreThreadDelivery(earlier, birth))
        assertIs<Outcome.Err>(view(2).restoreThreadDelivery(earlier, birth.copy(privateThread = archived)))
        assertIs<Outcome.Err>(view(2).restoreThreadDelivery(earlier, Reveal(birth.at)))
        assertIs<Outcome.Err>(view(3).restoreThreadDelivery(earlier, Reveal(Position(3, 3), room)))
        assertIs<Outcome.Err>(view(0).restoreThreadDelivery(earlier, Reveal(Position(3, 0), peer)))
    }

    @Test fun futureOrContradictoryHistoryCannotAddAPhantomRow() {
        for (extra in listOf(
            birth, earlier.last(), Reveal(Position(4, 1), peer), Reveal(Position(1, 0), peer),
            Reveal(Position(2, -1), peer), Reveal(Position(0, 1), peer),
        )) {
            assertIs<Outcome.Err>(view(1).restoreThreadDelivery(earlier + extra))
        }
        assertIs<Outcome.Err>(view(0).restoreThreadDelivery(listOf(Reveal(Position(1, -1), peer))))
        assertEquals(listOf(seeded), view(0).restoreThreadDelivery(listOf(Reveal(Position(2, 0)))).ok().rows.map { it.id })
    }
}
