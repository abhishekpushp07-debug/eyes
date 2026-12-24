package studio.ui.phone.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
public data class GhostKeys(
    val label: String,
    val cap: Color,
    val pressed: Highlight,
    val ink: Color,
    val reduceMotion: Boolean,
) {
    @Immutable
    public data class Highlight(
        val fill: Color,
        val ink: Color,
    )

    public constructor(
        label: String,
        cap: Color,
        highlight: Color,
        ink: Color,
        reduceMotion: Boolean,
    ) : this(label, cap, Highlight(highlight, ink), ink, reduceMotion)

    public val highlight: Color get() = pressed.fill
    public val highlightInk: Color get() = pressed.ink
}

private const val PANEL_DP = 188
private const val TEXT_SP = 15
private const val COLUMNS = 10
private const val CENTER = 0.5f
private const val SPACE_WIDTH = 5f
private const val RADIUS = 0.12f
private const val INSET = 0.08f
private const val CAP = 0.84f
private val rows = listOf("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM", " ")

private data class KeyCap(
    val key: Char,
    val origin: Offset,
    val size: Size,
    val text: TextLayoutResult,
    val textOrigin: Offset,
)

private fun keyCaps(
    area: Size,
    measure: TextMeasurer,
    keys: GhostKeys,
): List<KeyCap> {
    val unit = area.width / COLUMNS
    val height = area.height / rows.size
    val style = TextStyle(color = keys.ink, fontSize = TEXT_SP.sp)
    return rows.flatMapIndexed { line, row ->
        val width = if (row.isBlank()) SPACE_WIDTH * unit else unit
        val start = (area.width - row.length * width) * CENTER
        row.mapIndexed { index, key ->
            val x = start + width * index
            val y = line * height
            val text = measure.measure(if (key == ' ') keys.label else key.toString(), style)
            KeyCap(
                key,
                Offset(x + INSET * unit, y + INSET * height),
                Size(width - INSET * unit / CENTER, height * CAP),
                text,
                Offset(x + (width - text.size.width) * CENTER, y + (height - text.size.height) * CENTER),
            )
        }
    }
}

/** Decorative only. The supplier is read in draw, never in composition or layout. */
@Composable
public fun ghostKeyboard(
    keys: GhostKeys,
    lit: () -> Char?,
) {
    if (LocalSearchKeyboard.current) return
    val measure = rememberTextMeasurer()
    Canvas(
        Modifier.fillMaxWidth().height(PANEL_DP.dp).drawWithCache {
            val caps = keyCaps(size, measure, keys)
            val radius = CornerRadius(size.height / rows.size * RADIUS)
            onDrawBehind {
                val active = if (keys.reduceMotion) null else lit()?.uppercaseChar()
                for (index in caps.indices) {
                    val cap = caps[index]
                    val pressed = cap.key == active
                    val fill = if (pressed) keys.highlight else keys.cap
                    val ink = if (pressed) keys.highlightInk else keys.ink
                    drawRoundRect(fill, cap.origin, cap.size, radius)
                    drawText(cap.text, color = ink, topLeft = cap.textOrigin)
                }
            }
        },
    ) {}
}
