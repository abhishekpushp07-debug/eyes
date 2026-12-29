package studio.apps.social

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import studio.kernel.AssetId
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

private const val DOWN = 90f
private const val UP = -90f

/** Draws an asset of the title into the place it is given. */
internal typealias PictureSlot = @Composable (AssetId, Modifier) -> Unit

/** Stands beside the word for "kept", never alone. */
@Composable
internal fun KeptMark() {
    Icon(Icons.PinFilled, null, Modifier.size(Studio.dimens.space16), Studio.colors.pin)
}

/** Points to where the rest will stand, or stands. */
@Composable
internal fun Turned(open: Boolean) {
    Icon(
        Icons.Chevron,
        null,
        Modifier.size(Studio.dimens.space16).rotate(if (open) UP else DOWN),
        Studio.colors.accent,
    )
}

/** A day, a month, or what the following rows are. */
@Composable
internal fun Heading(
    label: String,
    modifier: Modifier = Modifier,
) {
    val size = Studio.dimens
    Text(
        label,
        modifier
            .fillMaxWidth()
            .padding(start = size.space16, end = size.space16, top = size.space24, bottom = size.space8)
            .heading(),
        Studio.type.label,
        Studio.colors.onSurfaceMedium,
    )
}

/** Says whether a list is open, and opens or closes it by name. */
internal fun Modifier.unfolds(
    open: Boolean,
    turn: () -> Unit,
): Modifier =
    semantics {
        val act = {
            turn()
            true
        }
        if (open) collapse(action = act) else expand(action = act)
    }
