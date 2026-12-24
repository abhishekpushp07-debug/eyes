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
import studio.apps.chat.timeline.MessageSpan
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
    val mentionBadge: Boolean,
)

internal fun groupAppearance(
    member: GroupMember,
    player: ContactId,
    first: Boolean,
    last: Boolean,
    spans: List<MessageSpan>,
): GroupAppearance {
    val outgoing = member.id == player
    val mention = spans.any { it is MessageSpan.Mention && it.member == player && it.bold }
    return GroupAppearance(
        member,
        outgoing,
        member.name.takeIf { first && !outgoing },
        last && !outgoing,
        mention,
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

private const val BLACK_POINT = 0.05f
private const val DEFAULT_SEED = 0L
private const val MIN_CONTRAST = 4.5f

/** Old messages keep their sender colour after the roster changes. Respect custom palettes. */
internal fun ColorTokens.senderColor(
    id: ContactId,
    seed: Int?,
): Color {
    val palette = listOf(accent, link, pin, proofRight, proofPartial)
    val index = (Hash.fnv1a64(id.value) xor (seed?.toLong() ?: DEFAULT_SEED)).mod(palette.size)
    val ink = palette[index]
    val label = ink.luminance() + BLACK_POINT
    val surface = bubbleIn.luminance() + BLACK_POINT
    val contrast = maxOf(label, surface) / minOf(label, surface)
    return if (contrast >= MIN_CONTRAST) ink else onBubbleIn
}
