package studio.ui.kit.tokens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Collections

public enum class MotionPath { Straight, Icon, Arc }

/** Progress is normalized. Spring durations are determined by the distance remaining. */
@Immutable
@Suppress("LongParameterList")
public class MotionSpec internal constructor(
    public val spec: FiniteAnimationSpec<Float>,
    public val durationMs: Int? = null,
    public val fromScale: Float = 1f,
    public val translation: Dp = 0.dp,
    public val fade: Boolean = false,
    public val path: MotionPath = MotionPath.Straight,
)

@Immutable
public class MotionTokens private constructor(
    public val reduced: Boolean,
) {
    public val bubbleIn: MotionSpec =
        select { MotionSpec(spring(0.82f, 380f), translation = 12.dp, fade = true) }
    public val sendFly: MotionSpec =
        select { MotionSpec(tween(220, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)), 220) }
    public val appOpen: MotionSpec =
        select { MotionSpec(spring(0.9f, 300f), fromScale = 0f, path = MotionPath.Icon) }
    public val appClose: MotionSpec = appOpen

    // A prepared sheet has its viewport laid out already. Leave a frame for the final draw.
    internal val preparedEntry: TweenSpec<Float> = timed(if (reduced) 0 else 48)
    public val sheetUp: MotionSpec = select { MotionSpec(spring(0.85f, 420f)) }
    public val bannerIn: MotionSpec = select { MotionSpec(spring(0.76f, 400f)) }
    public val pillIn: MotionSpec = select { fade(150) }
    public val pinDrop: MotionSpec = select { MotionSpec(tween(420), 420, path = MotionPath.Arc) }
    public val screenSleep: MotionSpec = select { fade(350) }
    public val press: MotionSpec =
        if (reduced) fade(0) else MotionSpec(tween(90), 90, fromScale = 0.97f)

    public val all: List<MotionSpec> =
        Collections.unmodifiableList(
            listOf(bubbleIn, sendFly, appOpen, appClose, sheetUp, bannerIn, pillIn, pinDrop, screenSleep, press),
        )

    private inline fun select(make: () -> MotionSpec): MotionSpec = if (reduced) shortFade else make()

    public companion object {
        /** For typed transitions tied to an authored duration, including IntSize and offsets. */
        public fun <T> timed(
            durationMs: Int,
            easing: Easing = FastOutSlowInEasing,
        ): TweenSpec<T> = tween(durationMs, easing = easing)

        /** Native return to rest after an interrupted drag, preserving velocity. */
        public fun <T> returning(): SpringSpec<T> = spring()

        private fun fade(ms: Int) = MotionSpec(tween<Float>(ms), ms, fade = true)

        private val shortFade = fade(100)
        public val Default: MotionTokens = MotionTokens(false)
        public val Reduced: MotionTokens = MotionTokens(true)
    }
}
