package studio.apps.chat

import androidx.compose.ui.graphics.luminance
import studio.apps.chat.live.senderColor
import studio.kernel.ContactId
import studio.ui.kit.tokens.ColorTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GroupSenderColorTest {
    @Test
    fun senderColorsRemainStableWhenRosterOrderChangesAndRespectBubbleContrast() {
        val members = List(MEMBERS) { ContactId("author-$it") }
        for (palette in listOf(ColorTokens.Light, ColorTokens.Dark)) {
            val colors = members.associateWith { palette.senderColor(it, null) }
            val changed = members.reversed().drop(REMOVED).associateWith { palette.senderColor(it, null) }
            assertEquals(colors - members.last(), changed)
            assertTrue(changed.values.distinct().size > REMOVED)
            val bubble = palette.bubbleIn.luminance() + OFFSET
            for (color in colors.values) {
                val ink = color.luminance() + OFFSET
                assertTrue(maxOf(ink, bubble) / minOf(ink, bubble) >= MIN_CONTRAST)
            }
            val override = palette.copy(accent = palette.bubbleIn, link = palette.bubbleIn)
            val weak = colors.entries.first { it.value == palette.accent || it.value == palette.link }
            assertEquals(palette.onBubbleIn, override.senderColor(weak.key, null))
        }
    }

    private companion object {
        const val MEMBERS = 12
        const val REMOVED = 1
        const val OFFSET = 0.05f
        const val MIN_CONTRAST = 4.5f
    }
}
