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
import studio.ui.kit.text.TextCache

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
        val plain = TextCache(measurer, budget.texts)
        RowLayouts(window, budget.rows, budget.texts) { key, width, _ ->
            val body = currentAnnotated.value(key)
            val type = currentStyle.value(key)
            val text =
                if (body.spanStyles.isEmpty() && body.paragraphStyles.isEmpty()) {
                    plain.layout(body.text, type, width)
                } else {
                    measurer.measure(
                        text = body,
                        style = type,
                        constraints = Constraints(maxWidth = width),
                        skipCache = true,
                    )
                }
            MeasuredText(text, text.textBounds())
        }
    }
}
