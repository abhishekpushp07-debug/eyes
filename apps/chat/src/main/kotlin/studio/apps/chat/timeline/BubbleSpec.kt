package studio.apps.chat.timeline

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

@Immutable
internal data class PixelSize(
    val width: Int,
    val height: Int,
)

internal data class PixelOffset(
    val x: Int,
    val y: Int,
)

/** Actual extents, including the right edge of the last line after bidi shaping. */
internal data class TextBounds(
    val size: PixelSize,
    val lastRight: Int,
    val lastHeight: Int,
)

@Suppress("LongParameterList") // Keep the resolved coordinates together for painting.
internal data class BubbleLayout(
    val size: PixelSize,
    val name: PixelOffset,
    val body: PixelOffset,
    val meta: PixelOffset,
    val sharedLine: Boolean,
    val clock: PixelOffset? = null,
)

internal data class BubbleCorners(
    val standard: Int,
    val bottomLeft: Int,
    val bottomRight: Int,
    val gapAfter: Int,
)

internal object BubbleSpec {
    private const val ZERO = 0
    private const val TWO = 2
    private const val WIDTH_PART = 4L
    private const val WIDTH_TOTAL = 5L
    private const val CAP_DP = 420
    private const val HORIZONTAL_DP = 10
    private const val VERTICAL_DP = 7
    private const val META_GAP_DP = 6
    private const val RADIUS_DP = 18
    private const val TAIL_DP = 6
    private const val IN_RUN_DP = 2
    private const val BETWEEN_DP = 10

    fun maxWidth(
        listWidth: Int,
        density: Float,
    ): Int = minOf((listWidth.coerceAtLeast(ZERO) * WIDTH_PART / WIDTH_TOTAL).toInt(), px(CAP_DP, density))

    fun contentWidth(
        maxWidth: Int,
        density: Float,
    ): Int = (maxWidth - TWO * px(HORIZONTAL_DP, density)).coerceAtLeast(ZERO)

    fun corners(
        outgoing: Boolean,
        last: Boolean,
        density: Float,
    ): BubbleCorners {
        val large = px(RADIUS_DP, density)
        val small = px(TAIL_DP, density)
        return BubbleCorners(
            standard = large,
            bottomLeft = if (last && !outgoing) small else large,
            bottomRight = if (last && outgoing) small else large,
            gapAfter = px(if (last) BETWEEN_DP else IN_RUN_DP, density),
        )
    }

    /** Measure each text block with the same contentWidth before placement. No post-measure wrapping. */
    fun measure(
        text: TextBounds?,
        name: PixelSize,
        meta: PixelSize,
        maxWidth: Int,
        density: Float,
    ): BubbleLayout {
        val width = maxWidth.coerceAtLeast(ZERO)
        val padX = minOf(px(HORIZONTAL_DP, density), width / TWO)
        val padY = px(VERTICAL_DP, density)
        val available = width - TWO * padX
        val metaWidth = meta.width.coerceIn(ZERO, available)
        val bodyY = padY + name.height
        val bodyBottom = bodyY + (text?.size?.height ?: ZERO)
        val right = text?.lastRight ?: ZERO
        val beside = right + px(META_GAP_DP, density) + metaWidth
        val shared = text != null && beside <= available && meta.height <= text.lastHeight
        val span = if (shared) beside else metaWidth
        val inner = maxOf(name.width, text?.size?.width ?: ZERO, span).coerceIn(ZERO, available)
        val metaY = if (shared) bodyBottom - meta.height else bodyBottom
        return BubbleLayout(
            size = PixelSize(inner + TWO * padX, metaY + meta.height + padY),
            name = PixelOffset(padX, padY),
            body = PixelOffset(padX, bodyY),
            meta = PixelOffset(padX + inner - metaWidth, metaY),
            sharedLine = shared,
        )
    }

    private fun px(
        dp: Int,
        density: Float,
    ): Int = (dp * density).roundToInt().coerceAtLeast(ZERO)
}
