package studio.surfaces.unlock

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio

/**
 * The words keep the height they need, and what is pressed shares the rest, up to the size it likes best. In large letters
 * on a small glass the gaps close first, then all of it scrolls. Nothing that is pressed is ever smaller than a finger.
 */
@Composable
internal fun padPage(
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val dimens = Studio.dimens
    val scroll = rememberScrollState()
    // A page that can scroll holds each press back for a moment. A pad that has room enough answers at once.
    val room = modifier.verticalScroll(scroll, enabled = scroll.maxValue > NONE)
    Layout(content, room.padding(horizontal = dimens.space24, vertical = dimens.space12)) { parts, glass ->
        val loose = glass.copy(minWidth = NONE, minHeight = NONE)
        val words = parts.filter { it.layoutId !is Keys }.associateWith { it.measure(loose) }
        val fingers = parts.sumOf { (it.layoutId as? Keys)?.fingers ?: NONE }
        val gaps = parts.size.dec()
        val left = glass.minHeight - words.values.sumOf { it.height }
        val finger = dimens.minTouchTarget.roundToPx()
        val gap = ((left - fingers * finger) / gaps).coerceIn(dimens.space4.roundToPx(), dimens.space12.roundToPx())
        val share = ((left - gaps * gap) / fingers).coerceAtLeast(finger)
        val placed =
            parts.map { part ->
                val key = part.layoutId as? Keys ?: return@map words.getValue(part)
                val height = share.coerceAtMost(key.best.dp.roundToPx()) * key.fingers
                part.measure(loose.copy(minHeight = height, maxHeight = height))
            }
        val height = placed.sumOf { it.height } + gaps * gap
        layout(glass.maxWidth, maxOf(height, glass.minHeight)) {
            var top = Alignment.CenterVertically.align(height, glass.minHeight).coerceAtLeast(NONE)
            for (part in placed) {
                part.place(Alignment.CenterHorizontally.align(part.width, glass.maxWidth, layoutDirection), top)
                top += part.height + gap
            }
        }
    }
}

/**
 * This is pressed: it stands [fingers] rows high, and each row is at [best] that many dp. Everything else on the pad is
 * words.
 */
internal fun Modifier.keys(
    fingers: Int,
    best: Int,
): Modifier = layoutId(Keys(fingers, best))

private data class Keys(
    val fingers: Int,
    val best: Int,
)

private const val NONE = 0
