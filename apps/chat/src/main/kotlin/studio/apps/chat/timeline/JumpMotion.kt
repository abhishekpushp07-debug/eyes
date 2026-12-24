package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import studio.ui.kit.tokens.MotionTokens

private const val CLEAR = 0f
private const val OPAQUE = 1f
private const val REVEAL_MS = 150

/** One jump per conversation. The caller cancels an earlier request before starting a replacement. */
internal class JumpMotion {
    private val opacity = Animatable(OPAQUE)
    private val highlight = Animatable(CLEAR)

    fun Modifier.listFade(): Modifier = graphicsLayer { alpha = opacity.value }

    fun tint(
        plan: JumpPlan,
        key: Long,
    ): Float = if (key == plan.key) plan.tint(key, highlight.value.toLong()) else CLEAR

    suspend fun execute(
        plan: JumpPlan,
        list: LazyListState,
    ) {
        try {
            if (plan.animateScroll) {
                list.animateScrollToItem(plan.index, plan.scrollOffset)
            } else {
                opacity.snapTo(CLEAR)
                list.scrollToItem(plan.index, plan.scrollOffset)
                opacity.animateTo(OPAQUE, MotionTokens.timed(REVEAL_MS))
            }
            highlight.snapTo(CLEAR)
            highlight.animateTo(HIGHLIGHT_MS.toFloat(), MotionTokens.timed(HIGHLIGHT_MS, easing = LinearEasing))
        } finally {
            withContext(NonCancellable) {
                opacity.snapTo(OPAQUE)
                highlight.snapTo(CLEAR)
            }
        }
    }
}
