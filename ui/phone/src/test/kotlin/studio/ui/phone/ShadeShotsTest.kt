package studio.ui.phone

import studio.ui.phone.shell.shadeGroups
import kotlin.test.Test
import kotlin.test.assertEquals

// The same delivery can be repeated with a newer preview.
@Suppress("MagicNumber")
internal class ShadeShotsTest {
    @Test
    fun newestContextFirstWithoutRepeatingADelivery() {
        val rows = listOf(1L to "a", 4L to "b", 2L to "b", 4L to "a", 3L to "c")
        val groups = shadeGroups(rows, "c", { it.first }, { it.second })
        assertEquals(listOf(listOf(4L to "a", 1L to "a"), listOf(2L to "b")), groups)
        assertEquals(emptyList(), shadeGroups(rows.take(1), "a", { it.first }, { it.second }))
    }
}
