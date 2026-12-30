package studio.apps.social

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import studio.apps.social.feed.Small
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

/** A mark beside a word is as large as the word is read. */
internal val Dp.read: Dp
    @Composable get() = with(LocalDensity.current) { value.sp.toDp() }

/** Stands beside the word for "kept", never alone. */
@Composable
internal fun KeptMark() {
    Icon(Icons.PinFilled, null, Modifier.size(Studio.dimens.space16.read), Studio.colors.pin)
}

/** Points to where the rest will stand, or stands. */
@Composable
internal fun Turned(open: Boolean) {
    Icon(
        Icons.Chevron,
        null,
        Modifier.size(Studio.dimens.space16.read).rotate(if (open) UP else DOWN),
        Studio.colors.accent,
    )
}

/** Points to a page that a touch opens. */
@Composable
internal fun Leads() {
    Icon(Icons.Chevron, null, Modifier.size(Studio.dimens.space16.read), Studio.colors.accent)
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

/** What stands where there is nothing. It has no knot: nothing begins here, and nothing was changed. */
@Composable
internal fun NothingHere(
    words: String,
    modifier: Modifier = Modifier,
) {
    val size = Studio.dimens
    Box(modifier.padding(horizontal = size.space16, vertical = size.space8)) { Small(words) }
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

/** What a screen reader can do with a thing without looking for the word under it. A deed without a name or a way is none. */
internal fun Modifier.named(vararg deeds: Pair<String?, (() -> Unit)?>): Modifier {
    val known =
        deeds.mapNotNull { (name, act) ->
            if (name == null || act == null) return@mapNotNull null
            CustomAccessibilityAction(name) {
                act()
                true
            }
        }
    return if (known.isEmpty()) this else semantics { customActions = known }
}
