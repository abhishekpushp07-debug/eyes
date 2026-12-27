package studio.apps.chat.list

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import studio.ui.kit.tokens.MotionTokens

private const val ENTER_MS = 200
private const val START = 0f
private const val SHOWN = 1f

@Stable
internal class ListMotion(
    motion: MotionTokens,
    surface: Color,
) {
    private val reducedMotion = motion.reduced
    private val press = if (reducedMotion) motion.pillIn.spec else motion.press.spec
    private val initialBadge = if (reducedMotion) START else motion.press.fromScale
    private val sheetUp =
        (motion.sheetUp.spec as? SpringSpec<Float>)?.let { SpringSpec<IntOffset>(it.dampingRatio, it.stiffness) }

    val movement: LazyItemScope.() -> Modifier = {
        if (reducedMotion) Modifier else Modifier.animateItem(null, sheetUp, null).background(surface)
    }

    @Composable
    fun badge(count: Int): Modifier {
        var before by remember { mutableIntStateOf(count) }
        val amount = remember { Animatable(SHOWN) }
        LaunchedEffect(count) {
            val rise = count > before
            before = count
            if (rise) {
                amount.snapTo(initialBadge)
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
        if (!newThread) return Modifier
        val amount = remember { Animatable(START) }
        LaunchedEffect(amount) { amount.animateTo(SHOWN, MotionTokens.timed(ENTER_MS)) }
        // Reserve the full row immediately. A press begun before the fade must not open it later.
        val visible by remember(amount) { derivedStateOf { amount.value > START } }
        return Modifier
            .layout { measurable, constraints ->
                val row = measurable.measure(constraints)
                layout(row.width, row.height) {
                    if (visible) row.place(IntOffset.Zero)
                }
            }.graphicsLayer {
                alpha = amount.value
                clip = !reducedMotion && alpha < SHOWN
                if (clip) shape = RowReveal(alpha)
            }
    }
}

// The entering row must use the same edge for clipping and hit testing.
private class RowReveal(
    private val progress: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Rectangle(Rect(START, START, size.width, size.height * progress))
}
