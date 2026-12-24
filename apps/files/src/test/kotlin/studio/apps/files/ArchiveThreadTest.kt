package studio.apps.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.apps.files.archive.ArchiveThread

class ArchiveThreadTest {
    @Test
    fun dateBreaksPreserveOriginalOrderAndIdentifiers() {
        val messages = List(COUNT) { it }
        val days = ArchiveThread(messages) { it / PER_DAY }.days
        assertEquals(COUNT / PER_DAY, days.size)
        assertThrows(UnsupportedOperationException::class.java) {
            (days.first().messages as MutableList<Int>).add(COUNT)
        }
        assertEquals(messages, days.flatMap { it.messages })
    }

    private companion object {
        const val COUNT = 8
        const val PER_DAY = 4
    }
}
