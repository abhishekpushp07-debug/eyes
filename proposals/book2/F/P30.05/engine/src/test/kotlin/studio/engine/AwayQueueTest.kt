package studio.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.engine.director.AwayQueue
import studio.engine.director.AwayQueue.Deadline
import studio.engine.director.AwayQueue.Due
import studio.engine.director.AwayQueue.External
import studio.engine.director.AwayQueue.PhoneReturns
import studio.engine.director.AwayQueue.Reminder
import studio.engine.director.AwayQueue.SceneEnds
import studio.engine.director.SceneRun
import studio.engine.director.SceneRun.Phone
import studio.engine.director.SceneRun.Reveal
import studio.kernel.PlaceId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.AttentionMode

class AwayQueueTest {
    private val away = SceneRun(PlaceId("hall"), null, Phone.AWAY, null, AttentionMode.FOLLOW)
    private val hand = away.copy(mode = Phone.IN_HAND)
    private val reminder = Due(2, StoryInstant(5), Reminder(12))
    private val skip = Due(3, StoryInstant(8), Deadline(4, null))
    private val zero = Due(4, StoryInstant(8), Deadline(5, 0))
    private fun begin() = assertNotNull(AwayQueue.begin<String>(7, false))

    private fun AwayQueue<String>.accept(id: Long, following: List<String>) =
        finish(id, following) { current, _ -> current === this }

    @Test fun onlyAnAcceptedReturnCanRequestACueAndAllSnapshotsAreFrozen() {
        val held = assertNotNull(begin().hold(7, reminder)?.hold(7, zero))
        val closed = assertNotNull(held.step(9, away, away, null, null)).queue
        val rows = mutableListOf("a")
        val first = assertNotNull(closed.delivered(7, reminder, rows))
        rows.clear()
        assertEquals(listOf("a"), first.notices)
        assertFailsWith<UnsupportedOperationException> { (first.pending as MutableList).clear() }
        assertFailsWith<UnsupportedOperationException> { (first.notices as MutableList).clear() }
        val final = assertNotNull(first.delivered(7, zero, listOf("b")))
        var saved: AwayQueue<String>? = first
        val accepted = mutableListOf<AwayQueue.Return<String>>()
        fun attempt() = final.finish(7, listOf("a")) { expected, result ->
            if (saved !== expected) return@finish false
            saved = null
            accepted.add(result)
        }
        assertNull(attempt())
        saved = final
        assertTrue(assertNotNull(attempt()).requestCue)
        assertNull(attempt())
        assertEquals(listOf("a", "b", "a"), accepted.single().notices)
        assertFailsWith<UnsupportedOperationException> { (accepted.single().notices as MutableList).clear() }
    }

    @Test fun middleReminderFiresImmediatelyAfterTheCountedEnd() {
        val entry = assertNotNull(begin().step(20, null, away, away, null))
        assertEquals(listOf(SceneRun.SceneStarts(away.place, null, Phone.AWAY, null), Reveal(21)), entry.signals)
        val held = assertNotNull(entry.queue.hold(7, reminder))
        assertNull(held.delivered(7, reminder, listOf("early")))
        assertNull(held.accept(7, emptyList()))
        val middle = assertNotNull(held.step(21, away, away, away, null))
        assertEquals(listOf(Reveal(22)), middle.signals)
        val end = assertNotNull(middle.queue.step(22, away, away, null, null))
        assertEquals(listOf(Reveal(23), SceneEnds(1)), end.signals)
        assertEquals(reminder, end.queue.pending.first())
        assertNull(end.queue.accept(7, emptyList()))
        val fired = assertNotNull(end.queue.delivered(7, reminder, listOf("r")))
        val result = assertNotNull(fired.accept(7, listOf("thread")))
        assertEquals(listOf("r", "thread"), result.notices)
        assertTrue(result.requestCue)
    }

    @Test fun rejectOverlapPhoneWritesOldCallbacksAndConflictingPositionsWithoutAdvancing() {
        assertNull(AwayQueue.begin<String>(7, true))
        val held = assertNotNull(begin().hold(7, reminder))
        assertSame(held, held.hold(7, reminder.copy()))
        assertNull(held.hold(6, skip))
        assertNull(held.hold(7, skip.copy(order = 2)))
        assertNull(held.step(2, away, hand, null, null))
        assertNull(held.step(2, away, away, null, ThreadId("wrong")))
        val queue = assertNotNull(held.step(2, away, away, null, null)).queue
        assertNull(queue.hold(7, zero))
        assertNull(queue.step(3, away, away, null, null))
        assertNull(queue.delivered(6, reminder, emptyList()))
        assertNull(queue.delivered(7, skip, emptyList()))
        assertEquals(listOf(reminder), queue.pending)
    }

    @Test fun selectedNeighboursControlJoinsAndAnEmptyReturnStaysSilent() {
        val adjacent = away.copy(heading = "ignored", attention = AttentionMode.FREE)
        val first = assertNotNull(begin().step(4, hand, away, adjacent, null))
        assertEquals(listOf(Reveal(5)), first.signals)
        assertFalse(first.queue.returning)
        val last = assertNotNull(first.queue.step(5, away, adjacent, hand, null))
        assertEquals(listOf(Reveal(6), PhoneReturns(0)), last.signals)
        assertFalse(assertNotNull(last.queue.accept(7, emptyList())).requestCue)
        assertEquals(listOf(Reveal(7), SceneRun.SceneEnds), hand.step(6, adjacent, null, null, null))
        val other = away.copy(spot = "east")
        assertEquals(SceneEnds(0), assertNotNull(begin().step(5, away, adjacent, other, null)).signals.last())
    }

    @Test fun restoreAtEveryCutPreservesEqualArrivalsAndOneReturn() {
        val one = Due(0, StoryInstant(2), External(2, 0))
        val two = Due(1, StoryInstant(2), External(2, 1))
        val ordered = listOf(one, two, reminder, skip, zero)
        val held = ordered.reversed().fold(begin()) { queue, item -> assertNotNull(queue.hold(7, item)) }
        val exit = assertNotNull(held.step(9, away, away, null, null))
        assertEquals(SceneEnds(5), exit.signals.last())
        val history = ordered.runningFold(exit.queue) { queue, item ->
            assertNotNull(queue.delivered(7, item, notice(item)))
        }
        for ((cut, restored) in history.withIndex()) {
            assertEquals(ordered.drop(cut), restored.pending)
            var queue = restored
            for (old in ordered.take(cut)) assertNull(queue.delivered(7, old, notice(old)))
            for (item in ordered.drop(cut)) queue = assertNotNull(queue.delivered(7, item, notice(item)))
            assertNull(queue.accept(6, emptyList()))
            val result = assertNotNull(queue.accept(7, listOf("b", "a", "b")))
            assertEquals(listOf("external", "external", "r12", "option0", "b", "a", "b"), result.notices)
            assertTrue(result.requestCue)
        }
    }

    private fun notice(item: Due): List<String> = when (val action = item.action) {
        is Deadline -> listOfNotNull(action.option?.let { "option$it" })
        is Reminder -> listOf("r${action.seq}")
        is External -> listOf("external")
    }

    @Test fun oneHundredSeededScriptsMatchUnboundNoticesAtTheSameStoryTimes() {
        repeat(100) { seed ->
            val random = Random(seed)
            val minutes = List(random.nextInt(16)) { random.nextLong(1, 11) }.sorted()
            val script = minutes.mapIndexed { i, minute ->
                val action = when (random.nextInt(4)) {
                    0 -> Reminder(i)
                    1 -> Deadline(i, null)
                    2 -> Deadline(i, 0)
                    else -> External(i, 0)
                }
                Due(i.toLong(), StoryInstant(minute), action)
            }
            val threads = List(random.nextInt(10)) { i -> "thread$i" }
            val expected = script.flatMap(::notice) + threads
            var queue = begin()
            val prefix = random.nextInt(100)
            for (minute in 1L..10L) {
                val due = script.filter { it.at == StoryInstant(minute) }.shuffled(random)
                for (item in due) {
                    queue = assertNotNull(queue.hold(7, item))
                    assertSame(queue, queue.hold(7, item))
                }
                val step = assertNotNull(queue.step(
                    prefix + minute.toInt() - 1, away.takeIf { minute > 1 }, away, away.takeIf { minute < 10 }, null,
                ))
                queue = step.queue
                assertEquals(Reveal(prefix + minute.toInt()), step.signals.filterIsInstance<Reveal>().single())
                if (minute < 10) {
                    assertFalse(queue.returning)
                    assertTrue(step.signals.all { it is SceneRun.SceneStarts || it is Reveal })
                } else {
                    assertEquals(SceneEnds(script.size), step.signals.last())
                }
            }
            assertEquals(script, queue.pending)
            for (item in script) queue = assertNotNull(queue.delivered(7, item, notice(item)))
            val returned = assertNotNull(queue.accept(7, threads))
            assertEquals(expected, returned.notices, "seed=$seed")
            assertEquals(expected.isNotEmpty(), returned.requestCue, "seed=$seed")
        }
    }
}
