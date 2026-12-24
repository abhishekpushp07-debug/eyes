package studio.apps.chat.media

import androidx.compose.runtime.Immutable

/** Keep development-only text out of persistent row models, accessibility labels and cache keys. */
@Immutable
internal data class ArtPlaceholder(
    val assetId: String,
    val widthPx: Int,
    val heightPx: Int,
    val sender: String,
    val time: String,
) {
    val ratio: Float
        get() = if (widthPx > EMPTY && heightPx > EMPTY) widthPx.toFloat() / heightPx else SQUARE

    val hue: Float get() = Math.floorMod(assetId.hashCode(), CIRCLE_DEGREES).toFloat()

    fun displayBrief(
        developmentPack: Boolean,
        debuggable: Boolean,
        read: () -> String?,
    ): String? = if (developmentPack && debuggable) read()?.takeUnless { it.isBlank() } else null

    private companion object {
        const val EMPTY = 0
        const val SQUARE = 1f
        const val CIRCLE_DEGREES = 360
    }
}
