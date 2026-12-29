package studio.ui.phone.scene

import kotlin.math.pow
import studio.kernel.AssetId
import studio.script.model.Grade
import studio.script.model.PlaceDef

/** Opaque sRGB endpoints and a translucent wash drawn over cropped art. */
internal enum class PlacePalette(val top: Int, val bottom: Int, val wash: Int) {
    DAY(0xff49636c.toInt(), 0xff213945.toInt(), 0x16ffe6b9),
    DUSK(0xff684957.toInt(), 0xff272339.toInt(), 0x3c963c42),
    NIGHT(0xff202b42.toInt(), 0xff0d111b.toInt(), 0x7511244c),
    INTERIOR(0xff51473e.toInt(), 0xff251f20.toInt(), 0x35372014),
}

/** Prepare once per decoded image off the draw path. No pixels are retained. */
internal class PlaceBackdrop(
    place: PlaceDef,
    decodedId: AssetId? = null,
    pixels: IntArray? = null,
) {
    val id = place.id
    val name = place.name
    val palette = when (place.grade) {
        Grade.DAY -> PlacePalette.DAY
        Grade.DUSK -> PlacePalette.DUSK
        Grade.NIGHT -> PlacePalette.NIGHT
        Grade.INTERIOR -> PlacePalette.INTERIOR
    }
    val image = place.backdrop?.takeIf { it == decodedId && pixels != null && pixels.isNotEmpty() }
    private val depth = place.depth?.takeIf { image != null }
    private val flatPeak = maxOf(luminance(palette.top), luminance(palette.bottom))
    val flatScrim = scrim(flatPeak)
    val imageScrim = if (image == null || pixels == null) {
        flatScrim
    } else {
        // Include every possible crop and parallax offset. The dark vignette can only lower this bound.
        val peak = pixels.maxOf(::luminance)
        val alpha = (palette.wash ushr 24) / 255.0
        scrim(peak * (1 - alpha) + luminance(palette.wash) * alpha)
    }

    fun depthMap(available: AssetId?, allowed: Boolean): AssetId? = depth?.takeIf { allowed && it == available }

    private companion object {
        // Upper bound in linear light also holds for an sRGB source-over blend with black.
        const val MAX_LUMINANCE = 1.05 / 4.5 - 0.05
        val linear = DoubleArray(256) {
            val channel = it / 255.0
            if (channel <= 0.04045) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)
        }

        fun luminance(rgb: Int) =
            0.2126 * linear[rgb ushr 16 and 255] + 0.7152 * linear[rgb ushr 8 and 255] + 0.0722 * linear[rgb and 255]

        // Round up to a whole alpha byte so quantization cannot push white type below 4.5:1.
        fun scrim(peak: Double): Int =
            if (peak <= MAX_LUMINANCE) 0 else kotlin.math.ceil(255 * (1 - MAX_LUMINANCE / peak)).toInt()
    }
}
