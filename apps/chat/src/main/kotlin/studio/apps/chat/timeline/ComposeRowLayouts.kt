package studio.apps.chat.timeline

import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints

private const val DISABLED = 0
private const val CACHE_ROWS = 36
private const val CACHE_TEXTS = 600

internal data class RowCacheBudget(
    val rows: Int,
    val texts: Int,
)

internal val conversationBudget = RowCacheBudget(CACHE_ROWS, CACHE_TEXTS)

internal data class GlyphKey(
    val text: AnnotatedString,
    val style: TextStyle,
    val width: Int,
)

@Composable
internal fun rememberRowLayouts(
    listWidthPx: Int,
    revision: Long,
    budget: RowCacheBudget,
    style: (TextKey) -> TextStyle,
    annotated: (TextKey) -> AnnotatedString = { AnnotatedString(it.text) },
): RowLayouts<TextLayoutResult> {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = DISABLED)
    val window = LayoutWindow(listWidthPx, density.density, density.fontScale, revision)
    // Revision changes with fonts, locale and span policy. A recreated lambda is not a new style.
    val currentStyle = rememberUpdatedState(style)
    val currentAnnotated = rememberUpdatedState(annotated)
    return remember(window, measurer, budget) {
        // The kit's String-only cache cannot retain annotated runs. One LRU serves both kinds of text.
        RowLayouts(window, budget, resolve = { key, width ->
            GlyphKey(currentAnnotated.value(key), currentStyle.value(key), width)
        }) { key ->
            check(Looper.myLooper() === Looper.getMainLooper())
            val text =
                measurer.measure(
                    text = key.text,
                    style = key.style,
                    constraints = Constraints(maxWidth = key.width),
                    skipCache = true,
                )
            MeasuredText(text, text.textBounds())
        }
    }
}
