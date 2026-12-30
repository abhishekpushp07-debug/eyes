@file:Suppress("PackageDirectoryMismatch", "unused")

package android.graphics

import androidx.compose.ui.graphics.ImageBitmap

object Color {
    const val TRANSPARENT: Int = 0
}

/** A part of a picture that can only be read. */
class Bitmap internal constructor(
    private val image: ImageBitmap,
    private val left: Int,
    private val top: Int,
) {
    enum class Config { ARGB_8888 }

    fun copy(
        config: Config,
        mutable: Boolean,
    ): Bitmap = this

    fun getPixels(
        pixels: IntArray,
        offset: Int,
        stride: Int,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
    ): Unit = image.readPixels(pixels, left + x, top + y, width, height, offset, stride)

    companion object {
        fun createBitmap(
            source: Bitmap,
            x: Int,
            y: Int,
            width: Int,
            height: Int,
        ): Bitmap = Bitmap(source.image, source.left + x, source.top + y)
    }
}
