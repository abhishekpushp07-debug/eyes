package studio.ui.phone.paper

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap

/** The pictures of the running episode by their id, for a paper in the hand. The app gives them; without them a sheet is empty. */
public val LocalPaperPictures: ProvidableCompositionLocal<@Composable (String) -> ImageBitmap?> =
    staticCompositionLocalOf { { null } }
