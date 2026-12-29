package studio.surfaces.place

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import studio.kernel.AssetId
import studio.render.scene3d.api.Scene3d

/** What this phone can show of one place. The app reads the files and closes what it opened. */
@Stable
public class PlaceMedia(
    /** Null without a model, or on a phone that shall not turn one. */
    public val scene: Scene3d?,
    /** A still or a round in full size, null when it cannot be read. It leaves the main thread by itself. */
    public val picture: suspend (AssetId) -> ImageBitmap?,
)
