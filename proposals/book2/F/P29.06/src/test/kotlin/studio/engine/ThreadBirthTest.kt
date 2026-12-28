package studio.engine

import org.junit.Test
import studio.engine.query.ThreadBirth
import studio.engine.query.ThreadBirth.Emission
import studio.engine.query.ThreadBirth.NoticeRoute
import studio.engine.query.ThreadBirth.Position
import studio.engine.query.ThreadBirth.Reveal
import studio.engine.query.ThreadBirth.Row
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.ThreadId
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ThreadBirthTest {
    private val group = ThreadId("group")
    private val direct = ThreadId("direct")
    private val known = ThreadId("known")
    private val prior = listOf(
        Reveal(Position(2, 1), group),
        Reveal(Position(1, 30), known),
        Reveal(Position(1, 90), group),
    )
    private val privateItem = Reveal(Position(3, 17), group, direct)

    private fun <T> Outcome<T>.ok(): T = assertIs<Outcome.Ok<T>>(this).value

    private fun Outcome<*>.invalid() {
        assertEquals(ProblemCode.ENGINE_INVARIANT, assertIs<Outcome.Err>(this).problems.single().code)
    }

    private fun ThreadBirth.step(item: Reveal): Emission = assertNotNull(reveal(item).ok())

    @Test
    fun privateItemAppearsFirstExactlyOnceAndItsNoticeOpensTheFirstMessage() {
        val previous = ThreadBirth.resume(prior).ok()
        val before = previous.step(Reveal(Position(3, 16), known)).next
        assertEquals(listOf(known, group), before.rows.map { it.id })
        val birth = before.step(privateItem)
        assertEquals(Row(direct, privateItem.at, privateItem.at, true), birth.rows.first())
        assertEquals(before.rows, birth.rows.drop(1))
        assertEquals(NoticeRoute(direct, birth.rows.first().born), birth.notice)
        assertFalse(birth.next.rows.any { it.fresh })
        assertNull(birth.next.reveal(privateItem).ok())
        val after = birth.next.step(Reveal(Position(3, 18)))
        assertEquals(birth.next.rows, after.rows)
        assertNull(after.notice)
        assertEquals(1, listOf(birth, after).count { it.rows.any(Row::fresh) })
        assertEquals(listOf(known, group), before.rows.map { it.id })
    }

    @Test
    fun ordinaryMidEpisodeBirthDoesNotNeedAPrivateMessageOrAnUnknownContact() {
        val state = ThreadBirth.resume().ok()
        val first = state.step(Reveal(Position(1, 0), group))
        val middle = first.next.step(Reveal(Position(1, 49), known))
        assertEquals(listOf(known, group), middle.rows.map { it.id })
        assertEquals(listOf(true, false), middle.rows.map { it.fresh })
        assertNull(middle.notice)
        val next = middle.next.step(Reveal(Position(1, 51), group))
        assertEquals(listOf(group, known), next.rows.map { it.id })
        assertTrue(next.rows.none(Row::fresh))
        assertEquals(Position(1, 0), next.rows.first().born)
        assertEquals(Position(1, 51), next.rows.first().latest)
    }

    @Test
    fun repeatedMessagesKeepTheOriginalAnchorOfTheAlreadyIssuedNotice() {
        val first = ThreadBirth.resume().ok().step(privateItem)
        val followUp = privateItem.copy(at = Position(3, 19))
        val again = first.next.step(followUp)
        assertEquals(listOf(Row(direct, privateItem.at, followUp.at)), again.rows)
        assertEquals(NoticeRoute(direct, privateItem.at), first.notice)
        assertEquals(NoticeRoute(direct, followUp.at), again.notice)
    }

    @Test
    fun unorderedEarlierEpisodesSortByLastActivityAndNeverRebirthAnExistingThread() {
        val history = prior.toMutableList()
        val state = ThreadBirth.resume(history).ok()
        history.clear()
        assertEquals(listOf(group, known), state.rows.map { it.id })
        assertEquals(Row(group, Position(1, 90), Position(2, 1)), state.rows.first())
        val newEpisode = state.step(Reveal(Position(3, 1), known))
        assertTrue(newEpisode.rows.none { it.fresh })
        assertEquals(Row(known, Position(1, 30), Position(3, 1)), newEpisode.rows.first())
    }

    @Test
    fun midEpisodeRestoreProducesNoFreshRowOrDuplicateNotice() {
        val live = ThreadBirth.resume(prior).ok().step(privateItem)
        val restored = ThreadBirth.resume(listOf(privateItem) + prior).ok()
        assertEquals(live.next.rows, restored.rows)
        assertNull(restored.reveal(privateItem).ok())
        val next = Reveal(Position(3, 55), known)
        assertEquals(live.next.step(next).rows, restored.step(next).rows)
    }

    @Test
    fun conflictsAndRegressionsFailWithoutReplacingTheCurrentThread() {
        val settled = ThreadBirth.resume(prior).ok().step(privateItem).next
        val conflict = privateItem.copy(privateThread = known)
        settled.reveal(conflict).invalid()
        settled.reveal(privateItem.copy(context = null)).invalid()
        settled.reveal(Reveal(Position(3, 16), known)).invalid()
        settled.reveal(Reveal(Position(2, Int.MAX_VALUE), direct)).invalid()
        ThreadBirth.resume(listOf(privateItem, conflict)).invalid()
        ThreadBirth.resume(listOf(privateItem, privateItem)).invalid()
        assertNull(settled.reveal(privateItem).ok())
        assertEquals(direct, settled.rows.first().id)
    }

    @Test
    fun seedHistoryIsVisibleWithoutAnArrivalAndCannotBeInjectedAsANewItem() {
        val seed = Reveal(Position(1, -1), known)
        val old = ThreadBirth.resume(listOf(seed)).ok()
        assertEquals(listOf(Row(known, seed.at, seed.at)), old.rows)
        ThreadBirth.resume().ok().reveal(seed).invalid()
        ThreadBirth.resume(listOf(Reveal(Position(0, 1), known))).invalid()
        val latest = old.step(Reveal(Position(1, 1), known))
        assertEquals(listOf(Row(known, seed.at, Position(1, 1))), latest.rows)
    }

    @Test
    fun returnedRowsCannotMutateTheSettledHistory() {
        val first = ThreadBirth.resume(prior).ok().step(privateItem)
        assertFailsWith<UnsupportedOperationException> { (first.rows as MutableList<*>).clear() }
        assertFailsWith<UnsupportedOperationException> { (first.next.rows as MutableList<*>).clear() }
        assertEquals(3, first.next.rows.size)
    }

    @Test
    fun replayAndGroupedReconstructionAgreeAtEveryPrefix() {
        val random = Random(29)
        val ids = listOf(group, known, direct)
        val history = mutableListOf<Reveal>()
        val seen = mutableSetOf<ThreadId>()
        var state = ThreadBirth.resume().ok()
        repeat(6) { episode ->
            repeat(20) { index ->
                val at = Position(episode + 1, index * 3 + 1)
                val item = when (random.nextInt(3)) {
                    0 -> Reveal(at)
                    1 -> Reveal(at, ids.random(random))
                    else -> Reveal(at, group, ids.random(random))
                }
                val update = state.step(item)
                history.add(item)
                val id = item.destination
                val expected = if (id != null && seen.add(id)) listOf(id) else emptyList()
                assertEquals(expected, update.rows.filter(Row::fresh).map { it.id })
                assertEquals(item.privateThread?.let { NoticeRoute(it, at) }, update.notice)
                state = update.next
                assertEquals(state.rows, ThreadBirth.resume(history.shuffled(random)).ok().rows)
            }
        }
    }
}
