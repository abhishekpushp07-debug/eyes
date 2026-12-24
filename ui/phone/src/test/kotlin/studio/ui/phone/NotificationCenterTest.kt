package studio.ui.phone

import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.NoticeProjections
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NotificationCenterTest {
    private val six =
        listOf("a", "b", "a", "c", "b", "a").mapIndexed { index, key ->
            Arrival(index.toLong(), key, key.uppercase(), "Message $index")
        }
    private val selection = NoticeSelection(six, BadgeCounts())
    private val empty = NotificationCenter<String>()

    @Test
    fun groupsByMostRecentAndPrunesFocus() {
        val first = empty.advance(selection.copy(notices = six.reversed()), START)
        assertEquals(listOf("a", "b", "c"), first.lockStack.map { it.newest.context })
        assertEquals(listOf(THREE, TWO, ONE), first.lockStack.map { it.count })
        assertEquals(six.last(), first.lockStack.first().newest)
        val focused = first.advance(selection.copy(focus = "a"), START)
        assertEquals(listOf("b", "c"), focused.lockStack.map { it.newest.context })
        assertEquals("b", focused.banner?.context)
    }

    @Test
    fun lockRetainsRowsAndUnlockDoesNotReplay() {
        val locked = empty.advance(selection.copy(locked = true), START)
        assertNull(locked.banner)
        assertEquals(THREE, locked.lockStack.size)
        assertNull(locked.advance(selection, MINIMUM).banner)
    }

    @Test
    fun queuedNoticesChangeExactlyOnDeadlineAndUseFreshText() {
        val first = empty.advance(selection.copy(notices = six.take(TWO)), START)
        val waiting = first.advance(selection, MINIMUM - ONE)
        assertEquals(six.first(), waiting.banner)
        assertEquals(MINIMUM, waiting.queue.deadlineMs())
        val edited = six[TWO - ONE].copy(preview = "Removed")
        val next = waiting.advance(selection.copy(notices = listOf(edited)), MINIMUM)
        assertEquals(edited, next.banner)
        assertEquals(emptyList(), next.queue.pending)
    }

    @Test
    fun isolatedSelectorsSkipUnchangedValues() =
        runBlocking {
            val first = empty.advance(selection, START)
            val second = first.advance(selection, MINIMUM)
            val views = NoticeProjections(flowOf(empty, first, first, second))
            assertEquals(listOf(empty.lockStack, first.lockStack), views.lockStack.toList())
            assertEquals(listOf(null, six.first(), six[TWO - ONE]), views.banner.toList())
            assertEquals(listOf(selection.badges), views.badges.toList())
        }

    private companion object {
        const val START = 0L
        const val MINIMUM = 1_200L
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
    }
}
