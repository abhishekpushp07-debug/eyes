package studio.ui.phone.envelope

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

/** A sentence as it stood in a conversation: what [his] thumb sent on the right, what he was told or asked on the left. */
@Composable
public fun Spoken(
    words: String,
    his: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = Studio.colors
    Box(Modifier.fillMaxWidth(), if (his) Alignment.CenterEnd else Alignment.CenterStart) {
        Text(
            words,
            modifier
                .background(if (his) colors.bubbleOut else colors.bubbleIn, Studio.shapes.bubble)
                .padding(Studio.dimens.space12),
            style = Studio.type.body,
            color = if (his) colors.onBubbleOut else colors.onBubbleIn,
        )
    }
}
