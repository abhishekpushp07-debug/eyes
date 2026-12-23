package studio.apps.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.apps.files.log.LogViewer

class LogSelectionTest {
    @Test
    fun onlyAdjacentRowsYieldAnIntervalInStoryOrder() {
        val rows = LogViewer(listOf(C, B, A))
        rows.select(A)
        rows.select(C)
        assertNull(rows.gap())
        rows.select(B)
        assertEquals(A to B, rows.gap())
        rows.select(A)
        assertNull(rows.gap())
    }

    @Test
    fun invalidRowCannotLeaveAnEarlierIntervalSelected() {
        val rows = LogViewer(listOf(A, B))
        rows.select(A)
        rows.select(B)
        assertEquals(A to B, rows.gap())
        rows.select(C)
        assertNull(rows.first)
        assertNull(rows.second)
        assertNull(rows.gap())
    }

    private companion object {
        const val A = 1
        const val B = 2
        const val C = 3
    }
}
