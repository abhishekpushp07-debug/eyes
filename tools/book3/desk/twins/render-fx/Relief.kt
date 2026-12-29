package studio.render.fx.relief

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import studio.render.fx.FxParams

public fun interface Lamp {
    public fun at(): Offset
}

@Immutable
public class ReliefParams(internal val heights: Bitmap, internal val lamp: Lamp) : FxParams
