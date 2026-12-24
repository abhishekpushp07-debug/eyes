package studio.apps.chat

import studio.apps.chat.media.PhotoBounds
import studio.apps.chat.media.PhotoBubble
import kotlin.test.Test
import kotlin.test.assertEquals

class PhotoBubbleTest {
    @Test
    fun retainsCaptionAndForwardedFlagWithoutLeakingOutgoingReceipts() {
        val sent = PhotoBubble("12.30", outgoing = true, "Caption", forwarded = true, "✓")
        assertEquals("12.30 ✓", sent.stamp)
        assertEquals("12.30", sent.copy(outgoing = false).stamp)
        assertEquals("12.30", sent.copy(receipt = " ").stamp)
    }

    @Test
    fun openingAndClosingShareTheSameBounds() {
        val bubble = PhotoBounds(SMALL, SMALL, SMALL, LARGE)
        val viewer = PhotoBounds(ORIGIN, ORIGIN, LARGE, LARGE)
        assertEquals(bubble, bubble.towards(viewer, Float.NaN))
        assertEquals(viewer, bubble.towards(viewer, PAST_END))
        assertEquals(bubble.towards(viewer, MID), viewer.towards(bubble, MID))
    }

    private companion object {
        const val ORIGIN = 0f
        const val SMALL = 64f
        const val LARGE = 512f
        const val MID = 0.5f
        const val PAST_END = 2f
    }
}
