package studio.apps.chat.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

private const val RING_DP = 2

/** A disc for messages nobody has opened, a ring as soon as another device has. The number inside is the same. */
internal fun Modifier.unreadBadge(
    opened: Boolean,
    palette: RowPalette,
): Modifier =
    if (opened) {
        border(RING_DP.dp, palette.accent, CircleShape)
    } else {
        background(palette.accent, CircleShape)
    }

internal fun RowPalette.badgeText(opened: Boolean): TextStyle = meta.copy(color = if (opened) accent else onAccent)
