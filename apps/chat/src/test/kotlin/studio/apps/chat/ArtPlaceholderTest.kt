package studio.apps.chat

import studio.apps.chat.media.ArtPlaceholder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ArtPlaceholderTest {
    private val card = ArtPlaceholder("sample", LANDSCAPE, PORTRAIT, "Sender", "12.30")

    @Test
    fun eitherReleaseGuardPreventsAnyBriefAccess() {
        assertNull(card.displayBrief(true, false) { error("release build read a brief") })
        assertNull(card.displayBrief(false, true) { error("release pack read a brief") })
        assertNull(card.displayBrief(false, false) { error("release build read a brief") })
        assertNull(card.displayBrief(true, true) { " " })
        assertEquals("Test only", card.displayBrief(true, true) { "Test only" })
    }

    @Test
    fun changingOrientationKeepsTintAndUpdatesRatio() {
        val portrait = card.copy(widthPx = PORTRAIT, heightPx = LANDSCAPE)
        assertEquals(card.hue, portrait.hue)
        assertEquals(LANDSCAPE.toFloat() / PORTRAIT, card.ratio)
        assertEquals(PORTRAIT.toFloat() / LANDSCAPE, portrait.ratio)
        assertEquals(SQUARE, card.copy(heightPx = INVALID).ratio)
    }

    private companion object {
        const val LANDSCAPE = 4
        const val PORTRAIT = 3
        const val INVALID = 0
        const val SQUARE = 1f
    }
}
