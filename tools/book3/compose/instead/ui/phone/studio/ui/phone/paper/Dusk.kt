package studio.ui.phone.paper

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.GraphicsLayerScope

/** Only a phone draws the tooth of the paper: it needs an Android bitmap. */
internal fun Modifier.dusk(lamp: LampState): Modifier = this

/** Newer than the desktop version used here. What lies on something else covers it. */
internal var GraphicsLayerScope.blendMode: BlendMode
    get() = BlendMode.SrcOver
    set(_) = Unit
