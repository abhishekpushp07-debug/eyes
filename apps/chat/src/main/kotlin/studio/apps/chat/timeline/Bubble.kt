package studio.apps.chat.timeline

import androidx.compose.runtime.Stable

internal data class BubbleShape(
    val size: PixelSize,
    val corners: BubbleCorners,
)

internal data class BubbleInk(
    val background: Long,
    val name: Long,
    val text: Long,
    val meta: Long,
    val tint: Long,
)

internal interface BubbleCanvas<P, T> {
    fun fill(
        path: P,
        color: Long,
        alpha: Float,
    )

    fun text(
        glyphs: T,
        position: PixelOffset,
        color: Long,
    )

    fun clock(position: PixelOffset)
}

/** Reuse identical outlines across rows. Include height and density-resolved corners to avoid distorted paths. */
@Stable
internal class BubblePaths<P : Any>(
    capacity: Int,
    private val make: (BubbleShape) -> P,
) {
    private val paths = BoundedCache<BubbleShape, P>(capacity)

    fun outline(shape: BubbleShape): P = paths.getOrPut(shape) { make(shape) }
}

internal class Bubble<P : Any, T : Any>(
    private val prepared: PreparedBubble<T>,
    private val outline: P,
    private val ink: BubbleInk,
) {
    /** Read selection and highlight when drawing. The cached measurements and path stay identical. */
    fun draw(
        canvas: BubbleCanvas<P, T>,
        tint: Float,
        background: Boolean = true,
    ) {
        if (background) canvas.fill(outline, ink.background, OPAQUE)
        val positions = prepared.layout
        prepared.name?.let { canvas.text(it, positions.name, ink.name) }
        canvas.text(prepared.body, positions.body, ink.text)
        positions.clock?.let { canvas.clock(it) }
        canvas.text(prepared.meta, positions.meta, ink.meta)
        if (tint > CLEAR) canvas.fill(outline, ink.tint, tint.coerceAtMost(OPAQUE))
    }

    private companion object {
        const val CLEAR = 0f
        const val OPAQUE = 1f
    }
}
