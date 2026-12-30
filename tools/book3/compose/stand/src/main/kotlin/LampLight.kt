@file:Suppress("PackageDirectoryMismatch", "UNUSED_PARAMETER")

package studio.render.fx.relief

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap

fun interface Lamp {
    fun at(): Offset
}

/** As in :render where no shader runs. */
fun lampLight(
    lamp: Lamp,
    heights: String?,
    image: @Composable (String) -> ImageBitmap?,
): Modifier? = null
