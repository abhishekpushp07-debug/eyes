package studio.surfaces.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/** The button stands beside the line it belongs to, and under it where the letters are so large that it would take half of the row. */
@Composable
internal fun LineAndButton(
    line: @Composable () -> Unit,
    button: @Composable () -> Unit,
) = Layout(listOf(line, button)) { (lines, buttons), limits ->
    val width = limits.maxWidth
    val press = buttons.singleOrNull()?.measure(Constraints(maxWidth = width))
    val taken = press?.width ?: NONE
    val under = taken > width / HALF
    val words = lines.single().measure(Constraints.fixedWidth(if (under) width else width - taken))
    val height = if (under) words.height + (press?.height ?: NONE) else maxOf(words.height, press?.height ?: NONE)
    layout(width, height) {
        words.placeRelative(NONE, if (under) NONE else (height - words.height) / HALF)
        press?.placeRelative(width - taken, if (under) words.height else (height - press.height) / HALF)
    }
}

private const val NONE = 0
private const val HALF = 2
