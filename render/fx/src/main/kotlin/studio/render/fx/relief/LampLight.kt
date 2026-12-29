package studio.render.fx.relief

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import studio.render.fx.Effects
import studio.render.fx.fx
import studio.render.fx.reliefRuns

/** The light of [lamp] on a sheet. Null where no shader draws it: the stills are due there, and [heights] is not even asked for. */
@Composable
public fun lampLight(
    lamp: Lamp,
    heights: @Composable () -> ImageBitmap?,
): Modifier? {
    val map = (if (reliefRuns()) heights() else null) ?: return null
    return remember(map, lamp) { Modifier.fx(Effects.RELIEF, ReliefParams(map.asAndroidBitmap(), lamp)) }
}
