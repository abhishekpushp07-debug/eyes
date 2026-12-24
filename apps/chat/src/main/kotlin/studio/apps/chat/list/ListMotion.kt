package studio.apps.chat.list

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import studio.ui.kit.tokens.MotionTokens

private const val ENTER_MS = 200
private const val START = 0f
private const val BADGE_SMALL = 0.82f
private const val SHOWN = 1f
private const val CENTER = 0.5f

@Stable
internal class ListMotion(
    private val reducedMotion: Boolean,
    private val sheetUp: FiniteAnimationSpec<IntOffset>,
    private val press: FiniteAnimationSpec<Float>,
) {
    val movement: LazyItemScope.() -> Modifier = {
        if (reducedMotion) Modifier else Modifier.animateItem(null, sheetUp, null)
    }

    @Composable
    fun badge(count: Int): Modifier {
        var before by remember { mutableIntStateOf(count) }
        val amount = remember { Animatable(SHOWN) }
        LaunchedEffect(count) {
            val rise = count > before
            before = count
            if (rise) {
                amount.snapTo(if (reducedMotion) START else BADGE_SMALL)
                amount.animateTo(SHOWN, press)
            } else {
                amount.snapTo(SHOWN)
            }
        }
        return Modifier.graphicsLayer {
            if (reducedMotion) {
                alpha = amount.value
            } else {
                scaleX = amount.value
                scaleY = amount.value
            }
        }
    }

    @Composable
    fun appear(newThread: Boolean): Modifier {
        val amount = remember { Animatable(if (newThread) START else SHOWN) }
        LaunchedEffect(Unit) { if (newThread) amount.animateTo(SHOWN, MotionTokens.timed(ENTER_MS)) }
        return Modifier.graphicsLayer {
            alpha = amount.value
            transformOrigin = TransformOrigin(CENTER, START)
            if (!reducedMotion) scaleY = amount.value
        }
    }
}
