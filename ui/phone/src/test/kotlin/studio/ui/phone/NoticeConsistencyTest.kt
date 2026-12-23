package studio.ui.phone

import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.Badges
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.ThreadReadState
import studio.ui.phone.shell.shadeGroups
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class NoticeConsistencyTest {
    private val threads = listOf(ThreadId("one"), ThreadId("two"), ThreadId("three"))
    private val app = AppId("inbox")

    @Test
    fun fiftyStepsKeepProjectedRowsAndReadCountsTogether() {
        var center = NotificationCenter<ThreadId>()
        val notices = mutableListOf<Arrival<ThreadId>>()
        val marks = mutableMapOf<ThreadId, Long>()
        repeat(50) { step ->
            val seq = step.toLong()
            val focus = if (step % 4 == 0) threads[(step + 1) % threads.size] else null
            if (focus != null) {
                marks[focus] = seq
                notices.removeAll { it.context == focus }
            }
            val thread = threads[step % threads.size]
            val latest = Arrival(seq, thread, thread.value, "Line $step")
            notices += latest
            val views = threads.map { state(it, seq, marks[it] ?: -1L) }
            val input = NoticeSelection(notices.toList(), Badges.counts(views), focus, locked = step % 7 == 0)
            center = center.advance(input, seq * 1_300L)
            val expected = notices.asReversed().groupBy { it.context }
            val shade = shadeGroups(input.notices, focus, { it.seq }, { it.context })
            assertEquals(expected.values.toList(), shade)
            assertEquals(shade.map { it.size }, center.lockStack.map { it.count })
            val lock = LockScreen(StoryInstant(seq), center.lockStack)
            assertEquals(expected.keys.toList(), lock.visibleRows.map { it.newest.context })
            assertEquals(expected.values.map { it.size }, lock.visibleRows.map { it.count })
            assertEquals(expected.values.map { it.first() }, lock.visibleRows.map { it.newest })
            if (input.locked) assertNull(center.banner) else assertEquals(latest, center.banner)
            assertEquals(
                notices.size,
                center.badges.threads.values
                    .sum(),
            )
            assertEquals(notices.size, center.badges.apps[app])
        }
    }

    private fun state(
        thread: ThreadId,
        through: Long,
        read: Long,
    ): ThreadReadState {
        val items = (0L..through).filter { threads[(it % threads.size).toInt()] == thread }
        return ThreadReadState(app, thread, items, read)
    }
}
