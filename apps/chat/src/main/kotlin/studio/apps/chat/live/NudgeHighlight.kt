package studio.apps.chat.live

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate

private const val FULL = 1f
private const val CLEAR = 0f
private const val TINT = 0.18f
private const val SHARE = 0.4f

/** Attach inside the active control's clip. No timer, sound, haptic, semantics or layout mutation. */
internal fun Modifier.nudgeHighlight(
    nudge: Nudge?,
    accent: Color,
    reduceMotion: Boolean,
    activeMs: () -> Long,
): Modifier {
    if (nudge == null) return this
    return drawWithCache {
        val band = Size(size.width * SHARE, size.height)
        val colour = accent.copy(alpha = TINT)
        val shine = Brush.horizontalGradient(listOf(Color.Transparent, colour, Color.Transparent), endX = band.width)
        onDrawWithContent {
            drawContent()
            val progress = nudge.fraction(activeMs())
            if (progress >= FULL) return@onDrawWithContent
            when {
                reduceMotion -> {
                    drawRect(colour)
                }

                nudge.target == NudgeTarget.OPTIONS -> {
                    clipRect {
                        translate((size.width + band.width) * progress - band.width, CLEAR) {
                            drawRect(shine, size = band)
                        }
                    }
                }

                else -> {
                    drawRect(colour, alpha = nudge.brightness(progress))
                }
            }
        }
    }
}
