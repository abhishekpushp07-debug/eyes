package studio.apps.social

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import studio.kernel.AssetId
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons

/** Draws an asset of the title into the place it is given. */
internal typealias PictureSlot = @Composable (AssetId, Modifier) -> Unit

/** Stands beside the word for "kept", never alone. */
@Composable
internal fun KeptMark() {
    Icon(Icons.PinFilled, null, Modifier.size(Studio.dimens.space16), Studio.colors.pin)
}
