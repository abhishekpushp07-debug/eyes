package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.kernel.StoryDate
import studio.ui.kit.tokens.MotionTokens

private const val HOLD_MS = 800L
private const val FADE_MS = 150
private const val CLEAR = 0f
private const val OPAQUE = 1f
private const val PAD_X = 12
private const val PAD_Y = 5

@Composable
internal fun dateChip(
    label: String,
    style: PillStyle,
    modifier: Modifier = Modifier,
) {
    BasicText(
        label,
        modifier.background(style.background, CircleShape).padding(PAD_X.dp, PAD_Y.dp),
        style = style.text,
    )
}

@Composable
internal fun rememberTopDay(
    state: LazyListState,
    date: (Long) -> StoryDate?,
): State<StoryDate?> {
    val dayFor = rememberUpdatedState(date)
    return remember(state) {
        derivedStateOf {
            // In a reversed column the largest visible index is at the top.
            val first = state.layoutInfo.visibleItemsInfo.maxByOrNull { it.index }
            (first?.key as? Long)?.let(dayFor.value)
        }
    }
}

/** Place as a sibling above the list, never as another lazy item. */
@Composable
internal fun floatingDateChip(
    state: LazyListState,
    date: (Long) -> StoryDate?,
    modifier: Modifier = Modifier,
    content: @Composable (StoryDate) -> Unit,
) {
    val day = rememberTopDay(state, date).value
    val scrolling = state.isScrollInProgress
    val opacity = remember(state) { Animatable(CLEAR) }
    LaunchedEffect(scrolling) {
        if (scrolling) {
            opacity.snapTo(OPAQUE)
        } else if (opacity.value > CLEAR) {
            delay(HOLD_MS)
            opacity.animateTo(CLEAR, MotionTokens.timed(FADE_MS))
        }
    }
    if (day != null) Box(modifier.graphicsLayer { alpha = opacity.value }) { content(day) }
}
