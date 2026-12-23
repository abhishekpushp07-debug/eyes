package studio.apps.evidence

import studio.apps.evidence.board.HeldPin
import studio.apps.evidence.board.PinSource
import studio.apps.evidence.card.PinCardData
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class PinCardDataTest {
    @Test
    fun projectionPreservesFullTitleWithoutCopyingLongDescription() {
        val source = PinSource("a", "Page", null, "day", "thumbnail")
        val title = "The time on the front door"
        val held = HeldPin("note", title, "Detail", source, true)
        val expected = PinCardData("note", title, "Page", "thumbnail", true)
        assertEquals(expected, PinCardData.from(held))
        assertNull(PinCardData.from(held.copy(source = source.copy(thumbnail = null))).thumbnail)
    }
}
