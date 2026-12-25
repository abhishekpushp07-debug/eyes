package studio.ui.phone.notify

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Stable
import studio.ui.kit.tokens.MotionTokens

private const val IMMEDIATE = 0

@Stable
internal data class BannerMotion(
    val durationMs: Int,
    val reduceMotion: Boolean,
    val spec: FiniteAnimationSpec<Float> =
        when {
            durationMs == IMMEDIATE -> snap()
            reduceMotion -> MotionTokens.Reduced.bannerIn.spec
            else -> MotionTokens.Default.bannerIn.spec
        },
)

internal sealed interface BannerAction<out C> {
    data class Open<C>(
        val context: C,
    ) : BannerAction<C>

    data class DismissOverlay(
        val seq: Long,
    ) : BannerAction<Nothing>
}
