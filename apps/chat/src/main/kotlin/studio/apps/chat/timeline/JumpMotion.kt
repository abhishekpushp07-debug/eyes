package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import studio.ui.kit.tokens.MotionTokens

private const val CLEAR = 0f
private const val OPAQUE = 1f
private const val REVEAL_MS = 150
private const val HALF = 2
private const val QUARTER = 4

/** One jump per conversation. The caller cancels an earlier request before starting a replacement. */
@Stable
internal class JumpMotion {
    private var active by mutableStateOf<JumpPlan?>(null)
    private val opacity = Animatable(OPAQUE)
    private val highlight = Animatable(CLEAR)

    fun Modifier.listFade(): Modifier = graphicsLayer { alpha = opacity.value }

    fun tint(key: Long): Float = active?.let { tint(it, key) } ?: CLEAR

    fun tint(
        plan: JumpPlan,
        key: Long,
    ): Float = if (key == plan.key) plan.tint(key, highlight.value.toLong()) else CLEAR

    suspend fun execute(
        plan: JumpPlan,
        list: LazyListState,
        reduced: Boolean = false,
    ) {
        try {
            if (!reduced && plan.animateScroll) {
                list.animateScrollToItem(plan.index, plan.scrollOffset)
            } else {
                if (!reduced) opacity.snapTo(CLEAR)
                list.scrollToItem(plan.index, plan.scrollOffset)
            }
            val measured = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == plan.key } ?: return
            val offset = (measured.size - list.layoutInfo.viewportSize.height) / HALF
            if (plan.scrollOffset != offset) list.scrollToItem(measured.index, offset)
            if (!reduced && !plan.animateScroll) opacity.animateTo(OPAQUE, MotionTokens.timed(REVEAL_MS))
            active = plan
            if (reduced) {
                highlight.snapTo(HIGHLIGHT_MS.toFloat() / QUARTER)
                delay(HIGHLIGHT_MS.toLong())
            } else {
                highlight.snapTo(CLEAR)
                highlight.animateTo(HIGHLIGHT_MS.toFloat(), MotionTokens.timed(HIGHLIGHT_MS, easing = LinearEasing))
            }
        } finally {
            active = null
            withContext(NonCancellable) {
                opacity.snapTo(OPAQUE)
                highlight.snapTo(CLEAR)
            }
        }
    }
}
