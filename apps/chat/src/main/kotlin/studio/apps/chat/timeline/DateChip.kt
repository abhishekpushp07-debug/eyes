package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.kernel.StoryDate
import studio.ui.kit.Studio
import studio.ui.kit.components.Pill
import studio.ui.kit.tokens.MotionTokens

private const val HOLD_MS = 800L
private const val FADE_MS = 150
private const val CLEAR = 0f
private const val OPAQUE = 1f
private const val PAD_X = 12
private const val PAD_Y = 5
private const val SOLID = 0.6f
private const val ROOM = 16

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

/** Track the clipped pill, independently of the message and any unknown-sender strip in its row. */
internal class InlineDates {
    private val visible = mutableStateSetOf<Long>()

    fun shows(key: Long): Boolean = key in visible

    @Composable
    fun track(key: Long): Modifier {
        DisposableEffect(this, key) { onDispose { visible.remove(key) } }
        return Modifier.onGloballyPositioned {
            if (it.boundsInRoot().isEmpty) visible.remove(key) else visible.add(key)
        }
    }
}

@Composable
internal fun rememberTopDay(
    state: LazyListState,
    inlineDates: InlineDates?,
    date: (Long) -> StoryDate?,
): State<StoryDate?> {
    val dayFor = rememberUpdatedState(date)
    return remember(state, inlineDates) {
        derivedStateOf {
            // In a reversed column the largest visible index is at the top.
            val first = state.layoutInfo.visibleItemsInfo.maxByOrNull { it.index }
            val key = first?.key as? Long ?: return@derivedStateOf null
            if (inlineDates?.shows(key) == true) null else dayFor.value(key)
        }
    }
}

internal class HeaderDate(
    current: State<StoryDate?>,
    val opacity: State<Float>,
    label: State<(StoryDate) -> String>,
) {
    val day by derivedStateOf { if (opacity.value > CLEAR) current.value else null }
    val format by label
}

internal val LocalHeaderDate = staticCompositionLocalOf<MutableState<HeaderDate?>?> { null }

/** The installed header owns the date's space. A standalone timeline keeps its own backdrop. */
@Composable
internal fun threadDateChip(
    state: LazyListState,
    date: (Long) -> StoryDate?,
    inlineDates: InlineDates,
    label: (StoryDate) -> String,
) {
    val slot = LocalHeaderDate.current
    if (slot == null) {
        floatingDateChip(state, date, inlineDates = inlineDates) { Pill(label(it)) }
    } else {
        val current = rememberTopDay(state, inlineDates, date)
        val opacity = rememberDateOpacity(state)
        val words = rememberUpdatedState(label)
        DisposableEffect(slot, current, opacity) {
            val chip = HeaderDate(current, opacity, words)
            slot.value = chip
            onDispose { if (slot.value === chip) slot.value = null }
        }
    }
}

/** Place as a sibling above the list, never as another lazy item. */
@Composable
internal fun floatingDateChip(
    state: LazyListState,
    date: (Long) -> StoryDate?,
    modifier: Modifier = Modifier,
    inlineDates: InlineDates,
    content: @Composable (StoryDate) -> Unit,
) {
    val day = rememberTopDay(state, inlineDates, date).value
    val opacity = rememberDateOpacity(state)
    val visible = remember(opacity) { derivedStateOf { opacity.value > CLEAR } }
    if (day == null || !visible.value) return
    val paper = Studio.colors.surface0
    val room = remember(paper) { Brush.verticalGradient(SOLID to paper, OPAQUE to paper.copy(alpha = CLEAR)) }
    // The messages end below the date instead of running under its letters.
    Box(modifier.graphicsLayer { alpha = opacity.value }.background(room).padding(bottom = ROOM.dp)) { content(day) }
}

@Composable
private fun rememberDateOpacity(state: LazyListState): State<Float> {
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
    return opacity.asState()
}
