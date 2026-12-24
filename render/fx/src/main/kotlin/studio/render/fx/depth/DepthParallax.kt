package studio.render.fx.depth

import kotlin.math.sqrt

internal enum class ParallaxPath { NONE, SHIFT, SHADER }

internal enum class ImageSurface { VIEWER, WALLPAPER, OTHER }

internal data class ParallaxInput(
    val surface: ImageSurface,
    val zoom: Float,
    val gesture: Boolean,
    val hasDepth: Boolean,
)

/** Draw-only offset. Image-space hit testing remains upstream of this transform. */
internal class DepthParallax(
    private val api: Int,
    private val aboveFloor: Boolean,
    private val shaderAllowed: Boolean,
) {
    var x = ZERO
        private set
    var y = ZERO
        private set

    fun path(input: ParallaxInput): ParallaxPath {
        val inactive = !aboveFloor || !input.hasDepth || input.gesture || input.zoom != ONE
        if (inactive || input.surface == ImageSurface.OTHER) return ParallaxPath.NONE
        return if (api >= SHADER_API && shaderAllowed) ParallaxPath.SHADER else ParallaxPath.SHIFT
    }

    fun update(
        path: ParallaxPath,
        tiltX: Float,
        tiltY: Float,
        widthPx: Float,
        density: Float,
    ) {
        val maximum =
            when (path) {
                ParallaxPath.NONE -> ZERO
                ParallaxPath.SHIFT -> MAX_SHIFT_DP * density
                ParallaxPath.SHADER -> WIDTH_FRACTION * widthPx
            }
        val tx = if (tiltX.isFinite()) tiltX.coerceIn(-ONE, ONE) else ZERO
        val ty = if (tiltY.isFinite()) tiltY.coerceIn(-ONE, ONE) else ZERO
        val length = sqrt(tx * tx + ty * ty).coerceAtLeast(ONE)
        x = tx / length * maximum
        y = ty / length * maximum
    }

    private companion object {
        const val SHADER_API = 33
        const val MAX_SHIFT_DP = 6f
        const val WIDTH_FRACTION = 0.012f
        const val ZERO = 0f
        const val ONE = 1f
    }
}
