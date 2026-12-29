package studio.ui.phone.call

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

private const val ICON = 16

/** Between the clock and the signs of the status bar, on a small phone with large words as well. */
private const val WIDEST = 168
private const val ONE_LINE = 1

/** The call, when it is small: a receiver and a name in the status bar. It rests there and does not blink. */
@Composable
internal fun callChip(
    name: String,
    says: String,
    back: () -> Unit,
) {
    val space = Studio.dimens
    Pressable(back, description = says) {
        Box(Modifier.background(Studio.colors.pill, Studio.shapes.pill)) {
            Row(
                Modifier.widthIn(max = WIDEST.dp).padding(horizontal = space.space12, vertical = space.space4),
                Arrangement.spacedBy(space.space4),
                Alignment.CenterVertically,
            ) {
                Icon(Icons.Phone, null, Modifier.size(ICON.dp), Studio.colors.onSurfaceHigh)
                Text(name, style = Studio.type.label, maxLines = ONE_LINE)
            }
        }
    }
}
