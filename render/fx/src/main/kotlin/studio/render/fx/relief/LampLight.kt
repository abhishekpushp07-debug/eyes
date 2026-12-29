package studio.render.fx.relief

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import studio.render.fx.Effects
import studio.render.fx.fx
import studio.render.fx.reliefRuns

/**
 * The light of [lamp] on a sheet. [heights] names its height picture. A sheet with nothing pressed into it has none, and gets dark
 * and shows its grain like any other. Null where the stills are due: no shader runs, or the picture is missing.
 */
@Composable
public fun lampLight(
    lamp: Lamp,
    heights: String?,
    image: @Composable (String) -> ImageBitmap?,
): Modifier? {
    if (!reliefRuns()) return null
    val map = (if (heights == null) remember { ImageBitmap(FLAT, FLAT) } else image(heights)) ?: return null
    return remember(map, lamp) { Modifier.fx(Effects.RELIEF, ReliefParams(map.asAndroidBitmap(), lamp)) }
}

/** One point has no slope. */
private const val FLAT = 1
