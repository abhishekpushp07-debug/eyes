package studio.ui.phone.examine

import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Numbers of conversations and of unread messages.
class StrangerLockTest {
    private fun shown(phone: StrangerPhone) =
        phone.notices("closed").map { Triple(it.newest.sender, it.newest.preview, it.count) }

    @Test
    fun `only what nobody has read lies on the glass, the newest first`() {
        val rows = listOf(StrangerSample.row(0, 3), StrangerSample.row(1, 0), StrangerSample.row(2))
        assertEquals(
            listOf(Triple("Ravi", "Call kar lena", 1), Triple("Asha", "Kidhar gaye?", 3)),
            shown(StrangerSample.phone(rows)),
        )
    }

    @Test
    fun `a message on another phone stays there`() {
        val rows = listOf(StrangerSample.row(0), StrangerSample.row(2))
        assertEquals(
            listOf(Triple("Asha", "Kidhar gaye?", 1)),
            shown(StrangerSample.phone(rows, threads = listOf(ThreadId("t0")))),
        )
    }

    @Test
    fun `an owner who shows no previews still shows who wrote and how often`() {
        assertEquals(
            listOf(Triple("Asha", "closed", 2)),
            shown(StrangerSample.phone(listOf(StrangerSample.row(0, 2)), previews = false)),
        )
    }

    @Test
    fun `every notice keeps its own place when a newer one arrives`() {
        val all = List(14, StrangerSample::row)
        val keys = StrangerSample.phone(all).notices("closed").map { it.newest.seq }
        assertEquals(14, keys.distinct().size)
        val later = all.map { if (it.id.value == "t0") it.copy(unread = 2, at = StrangerSample.row(20).at) else it }
        assertEquals(listOf(0L) + (keys - 0L), StrangerSample.phone(later).notices("closed").map { it.newest.seq })
    }
}
