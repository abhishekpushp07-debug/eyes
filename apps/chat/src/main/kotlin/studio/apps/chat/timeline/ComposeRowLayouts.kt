package studio.apps.chat.timeline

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

internal data class RowCacheBudget(
    val rows: Int,
    val texts: Int,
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
        RowLayouts(window, budget.rows, budget.texts) { key, width, _ ->
            val text =
                measurer.measure(
                    text = currentAnnotated.value(key),
                    style = currentStyle.value(key),
                    constraints = Constraints(maxWidth = width),
                    skipCache = true,
                )
            MeasuredText(text, text.textBounds())
        }
    }
}
