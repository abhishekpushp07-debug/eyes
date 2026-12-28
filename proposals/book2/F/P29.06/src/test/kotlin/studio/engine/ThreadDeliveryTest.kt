package studio.engine

import org.junit.Test
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.query.ThreadBirth.Position
import studio.engine.query.ThreadBirth.Reveal
import studio.engine.query.ThreadBirth.Row
import studio.engine.query.ThreadDelivery
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext.InThread
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class ThreadDeliveryTest {
    private val group = ThreadId("group")
    private val direct = ThreadId("direct")
    private val item = Reveal(Position(3, 17), group, direct)
    private val message = Notice(InThread(group), ContactId("member"), "sample", NoticeKind.GROUP, 17)
    private val prior = listOf(Reveal(Position(1, -1), group), Reveal(Position(2, 4), group))

    private fun <T> Outcome<T>.ok() = assertIs<Outcome.Ok<T>>(this).value

    @Test
    fun birthCommitsBeforeDeliveryAndSelectionOpensTheFirstPrivateItem() {
        val live = ThreadDelivery.resume(prior).ok()
        assertEquals(listOf(group), live.rows.map { it.id })
        var disk = emptyList<Reveal>()
        val inbox = mutableListOf<Notice>()
        assertTrue(live.dispatch(item, message, { disk = it; true }) { rows, notice ->
            assertEquals(Row(direct, item.at, item.at, true), rows.first())
            assertEquals(live.rows, ThreadDelivery.resume(disk).ok().rows)
            assertTrue(live.rows.none { it.fresh })
            inbox.add(requireNotNull(notice))
        }.ok())
        val chosen = inbox.single()
        assertEquals(message.copy(context = InThread(direct), kind = NoticeKind.MESSAGE), chosen)
        val row = live.rows.single { InThread(it.id) == chosen.context }
        assertEquals(item.at, row.born)
        assertEquals(row.born.seq, chosen.seq)
        val restored = ThreadDelivery.resume(disk.reversed()).ok()
        assertFalse(restored.dispatch(item, message, { error("resaved") }) { _, _ -> error("replayed") }.ok())
        assertEquals(live.rows, restored.rows)
    }

    @Test
    fun everyRestartKeepsBothEndpointsAndTheNonThreadCursor() {
        var live = ThreadDelivery.resume(prior).ok()
        val history = prior.toMutableList()
        repeat(60) { index ->
            val next = item.copy(at = Position(3, 17 + index))
            val reveal = if (index % 3 == 2) Reveal(next.at) else next
            val incoming = reveal.privateThread?.let { message.copy(seq = next.at.seq) }
            var disk = emptyList<Reveal>()
            assertTrue(live.dispatch(reveal, incoming, { disk = it; true }) { rows, notice ->
                assertEquals(index == 0, rows.any { it.fresh })
                assertEquals(incoming?.seq, notice?.seq)
                if (incoming == null) assertNull(notice)
            }.ok())
            history.add(reveal)
            assertTrue(disk.size <= 2 * live.rows.size + 1)
            live = ThreadDelivery.resume(disk).ok()
            assertEquals(ThreadDelivery.resume(history).ok().rows, live.rows)
            assertFalse(live.dispatch(reveal, incoming, { false }) { _, _ -> error("replayed") }.ok())
        }
    }

    @Test
    fun rejectedSaveAndMisroutedNoticesLeaveBirthAvailableForRetry() {
        val live = ThreadDelivery.resume(prior).ok()
        val before = live.rows
        for (bad in listOf(null, message.copy(seq = 18), message.copy(kind = NoticeKind.CALL),
            message.copy(context = InThread(ThreadId("other"))))) {
            assertIs<Outcome.Err>(live.dispatch(item, bad, { error("saved") }) { _, _ -> error("published") })
        }
        assertIs<Outcome.Err>(live.dispatch(item, message, { false }) { _, _ -> error("published") })
        assertEquals(before, live.rows)
        assertTrue(live.dispatch(item, message, { true }) { rows, _ -> assertTrue(rows.first().fresh) }.ok())
    }

    @Test
    fun nestedWriterRejectedAndPublisherFailureCannotReissueTheCommittedArrival() {
        val live = ThreadDelivery.resume().ok()
        val later = Reveal(Position(3, 18))
        fun reenter() {
            assertIs<Outcome.Err>(live.dispatch(later, null, { true }) { _, _ -> error("nested") })
        }
        assertFailsWith<IllegalArgumentException> {
            live.dispatch(item, message, { reenter(); true }) { _, _ ->
                reenter()
                throw IllegalArgumentException("detached")
            }
        }
        assertFalse(live.dispatch(item, message, { false }) { _, _ -> error("duplicate") }.ok())
        assertTrue(live.dispatch(later, null, { true }) { rows, _ -> assertFalse(rows.single().fresh) }.ok())
    }
}
