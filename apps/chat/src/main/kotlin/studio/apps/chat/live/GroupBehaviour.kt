package studio.apps.chat.live

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Hash
import studio.ui.kit.tokens.ColorTokens

private const val AVATAR = 24

/** Keep the sender's revealed presentation in the row snapshot even after a membership change. */
internal data class GroupMember(
    val id: ContactId,
    val name: String,
    val color: Color,
    val avatar: AssetId?,
)

internal data class GroupAppearance(
    val member: GroupMember,
    val outgoing: Boolean,
    val name: String?,
    val avatar: Boolean,
)

internal fun groupAppearance(
    member: GroupMember,
    player: ContactId,
    first: Boolean,
    last: Boolean,
): GroupAppearance {
    val outgoing = member.id == player
    return GroupAppearance(
        member,
        outgoing,
        member.name.takeIf { first && !outgoing },
        last && !outgoing,
    )
}

@Composable
internal fun groupBubble(
    appearance: GroupAppearance,
    avatar: @Composable (GroupMember) -> Unit,
    bubble: @Composable (String?, Color) -> Unit,
) {
    val arrangement = if (appearance.outgoing) Arrangement.End else Arrangement.Start
    Row(Modifier.fillMaxWidth(), horizontalArrangement = arrangement, verticalAlignment = Alignment.Bottom) {
        if (!appearance.outgoing) {
            Box(Modifier.size(AVATAR.dp)) {
                if (appearance.avatar) avatar(appearance.member)
            }
        }
        bubble(appearance.name, appearance.member.color)
    }
}

private const val VIOLET_HUE = 271f
private const val LEAF_HUE = 85f
private const val SATURATION = 0.72f
private const val LIGHT_INK = 0.75f
private const val DARK_INK = 0.27f
private const val MIDPOINT = 0.5f
private const val BLACK_POINT = 0.05f
private const val DEFAULT_SEED = 0L
private const val MIN_CONTRAST = 4.5f

/** Old messages keep their sender colour after the roster changes. Respect custom palettes. */
internal fun ColorTokens.senderColor(
    id: ContactId,
    seed: Int?,
    slot: Int? = null,
): Color {
    val lightness = if (bubbleIn.luminance() > MIDPOINT) DARK_INK else LIGHT_INK
    val violet = Color.hsl(VIOLET_HUE, SATURATION, lightness)
    val leaf = Color.hsl(LEAF_HUE, SATURATION, lightness)
    val palette = listOf(accent, danger, link, proofPartial, violet, leaf)
    val fallback = slot?.toLong() ?: (Hash.fnv1a64(id.value) xor (seed?.toLong() ?: DEFAULT_SEED))
    val ink = palette[fallback.mod(palette.size)]
    val label = ink.luminance() + BLACK_POINT
    val surface = bubbleIn.luminance() + BLACK_POINT
    val contrast = maxOf(label, surface) / minOf(label, surface)
    return if (contrast >= MIN_CONTRAST) ink else onBubbleIn
}
