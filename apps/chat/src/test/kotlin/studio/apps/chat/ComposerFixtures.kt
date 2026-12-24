package studio.apps.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import studio.apps.chat.composer.ComposerStyle
import studio.apps.chat.composer.ComposerWords

internal val sampleWords = ComposerWords("Message", "Send", "Complete") { "Your message, $it" }

// Explicit contrast pair for local diagnostic renders, separate from the unavailable kit tokens.
@Suppress("MagicNumber")
internal fun sampleComposer(dark: Boolean): ComposerStyle {
    val surface = if (dark) Color(0xFF111D22) else Color(0xFFE5EDE9)
    val input = if (dark) Color(0xFF23353C) else Color.White
    val accent = if (dark) Color(0xFF63DEC6) else Color(0xFF14685B)
    val ink = if (dark) Color.White else Color(0xFF18282A)
    return ComposerStyle(surface, input, accent, surface, TextStyle(color = ink, fontSize = 16.sp))
}
