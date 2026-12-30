package studio.apps.chat.media

import androidx.compose.runtime.Immutable
import studio.apps.chat.list.Receipt
import studio.apps.chat.timeline.TimeMark

/** A screen-space rectangle shared by the opening and closing transitions. */
internal data class PhotoBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    fun towards(
        end: PhotoBounds,
        progress: Float,
    ): PhotoBounds {
        val fraction = if (progress.isFinite()) progress.coerceIn(START, END) else START
        if (fraction == START) return this
        if (fraction == END) return end

        fun interpolate(
            from: Float,
            to: Float,
        ) = from + (to - from) * fraction

        return PhotoBounds(
            interpolate(left, end.left),
            interpolate(top, end.top),
            interpolate(width, end.width),
            interpolate(height, end.height),
        )
    }

    private companion object {
        const val START = 0f
        const val END = 1f
    }
}

@Immutable
@Suppress("LongParameterList") // All of it is shown on one picture.
internal data class PhotoBubble(
    val time: String,
    val outgoing: Boolean,
    val caption: String? = null,
    val forwarded: Boolean = false,
    val receipt: Receipt? = null,
    val mark: TimeMark? = null,
)
