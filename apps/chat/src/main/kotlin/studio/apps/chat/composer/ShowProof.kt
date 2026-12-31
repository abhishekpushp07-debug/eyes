package studio.apps.chat.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.apps.chat.rememberControlAction
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

/** Somebody asks to see something. The way to answer stands where he would write, and opens what he holds. */
@Composable
internal fun showProof(
    words: String,
    show: () -> Boolean,
) {
    val size = Studio.dimens
    val colors = Studio.colors
    val open = rememberControlAction(show)
    Box(Modifier.fillMaxWidth().background(colors.surface1).padding(size.space8)) {
        Pressable({ val _ = open() }, Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(colors.surface2, Studio.shapes.card)
                    .padding(horizontal = size.space16, vertical = size.space12),
                horizontalArrangement = Arrangement.spacedBy(size.space12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Pin, null, tint = colors.accent)
                Text(words, Modifier.weight(REST), Studio.type.body)
            }
        }
    }
}

private const val REST = 1f
