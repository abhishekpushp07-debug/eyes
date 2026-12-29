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
import studio.script.model.words.P64Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

private const val ICON = 16
private const val WIDEST = 200
private const val ONE_LINE = 1

/** The call, when it is small: a receiver and a name in the status bar. It rests there and does not blink. */
@Composable
internal fun callChip(
    name: String,
    asks: Boolean,
    back: () -> Unit,
) {
    val space = Studio.dimens
    val word = if (asks) P64Words.CALL_NOW else P64Words.BACK_TO_CALL
    Pressable(back, description = Studio.lexicon.text(word, "name" to name)) {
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
