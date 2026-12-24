package studio.apps.chat

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.RowPalette
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.SessionListStyle
import studio.apps.chat.list.ThreadLabel
import studio.kernel.Graphemes
import studio.kernel.Lexicon
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.ui.kit.Studio
import studio.ui.kit.components.Avatar
import studio.ui.kit.components.GroupAvatar
import studio.ui.kit.components.Text

private const val INITIAL = 1

/** Derive the list, header and info styles together so title overrides are applied to every route. */
@Composable
internal fun rememberChatStyle(
    cast: Cast,
    lexicon: Lexicon,
): SessionListStyle {
    val ink = Studio.colors
    val type = Studio.type
    val motion = Studio.motion
    val skin = LocalChatSkin.current
    return remember(cast, lexicon, ink, type, motion, skin) {
        val words = ChatStrings(lexicon)
        val contacts = cast.contacts.filter { it.kind == ContactKind.PERSON }.associateBy { it.id }
        val peers = cast.threads.associate { it.id to it.members.mapNotNull(contacts::get).singleOrNull() }
        val palette =
            RowPalette(
                type.body.copy(color = ink.onSurfaceHigh),
                type.bodySmall.copy(color = ink.onSurfaceMedium),
                type.meta.copy(color = ink.onSurfaceLow),
                if (skin.accent == AccentRole.MESSAGES) ink.link else ink.accent,
                ink.onAccent,
            )
        val style = RowStyle(palette, { label -> titleAvatar(label, peers[label.id]) }, words.typing, words::row)
        val sheet = motion.sheetUp.spec as? SpringSpec<Float>
        val placement = if (sheet == null) snap() else SpringSpec<IntOffset>(sheet.dampingRatio, sheet.stiffness)
        val badge = if (motion.reduced) motion.pillIn.spec else motion.press.spec
        SessionListStyle(style, ink.link, ListMotion(motion.reduced, placement, badge))
    }
}

@Composable
private fun titleAvatar(
    label: ThreadLabel,
    peer: Contact?,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val side = minOf(maxWidth, maxHeight)
        when {
            label.kind == ThreadKind.GROUP -> {
                GroupAvatar(side)
            }

            label.kind == ThreadKind.UNKNOWN_NUMBER -> {
                Unit
            }

            peer != null && label.kind != ThreadKind.SMS -> {
                Avatar(peer, side)
            }

            else -> {
                val initial = remember(label.title) { Graphemes.take(label.title.trim(), INITIAL).uppercase() }
                Box(Modifier.fillMaxSize().background(Studio.colors.surface3), contentAlignment = Alignment.Center) {
                    Text(initial, style = Studio.type.header, color = Studio.colors.link)
                }
            }
        }
    }
}
