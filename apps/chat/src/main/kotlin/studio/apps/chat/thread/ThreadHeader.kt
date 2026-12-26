package studio.apps.chat.thread

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.Skin
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.list.singleLine
import studio.apps.chat.proof.PatienceIndicator
import studio.apps.chat.proof.PatiencePips
import studio.script.model.ThreadKind
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.reportPhoneHeader

private const val TARGET = 48
internal const val HEADER_AVATAR_DP = 40
private const val GAP = 10
private const val WEIGHT = 1f

internal data class HeaderState(
    val label: ThreadLabel,
    val typing: Boolean = false,
    val online: Boolean = false,
    val lastSeen: String? = null,
    val members: List<String> = emptyList(),
)

internal class HeaderWords(
    val online: String,
    val seen: (String) -> String,
    val members: (List<String>) -> String,
    val heading: (String, String) -> String,
)

internal class HeaderActions(
    val backLabel: String,
    val back: () -> Unit,
    val info: () -> Unit,
    val callDisabled: String,
    val videoDisabled: String,
)

internal fun HeaderState.subtitle(
    skin: Skin,
    words: HeaderWords,
    typingLabel: String,
): String =
    when {
        label.kind == ThreadKind.ARCHIVE -> ""
        typing && skin.typing -> typingLabel
        label.kind == ThreadKind.GROUP -> words.members(members.map { it.trim().takeWhile { c -> !c.isWhitespace() } })
        online && skin.online -> words.online
        lastSeen != null && skin.online -> words.seen(lastSeen)
        else -> ""
    }

@Composable
internal fun threadHeader(
    selector: State<HeaderState>,
    style: RowStyle,
    words: HeaderWords,
    actions: HeaderActions,
    pips: PatiencePips? = null,
) {
    actions.threadHeader(selector, style, words, pips) {}
}

@Composable
internal fun HeaderActions.threadHeader(
    selector: State<HeaderState>,
    style: RowStyle,
    words: HeaderWords,
    pips: PatiencePips?,
    options: @Composable () -> Unit,
) {
    val data = selector.value
    val skin = LocalChatSkin.current
    val subtitle = data.subtitle(skin, words, style.typing)
    val keepsPresenceLine = skin.online && data.label.kind == ThreadKind.CHAT
    Row(Modifier.fillMaxWidth().reportPhoneHeader(), verticalAlignment = Alignment.CenterVertically) {
        control(Icons.Back, backLabel, style, this@threadHeader.back)
        val area =
            Modifier
                .weight(WEIGHT)
                .defaultMinSize(minHeight = TARGET.dp)
                .clickable(role = Role.Button, onClick = info)
                .clearAndSetSemantics {
                    heading()
                    role = Role.Button
                    contentDescription = words.heading(data.label.title, subtitle)
                    onClick {
                        info()
                        true
                    }
                }
        Row(area, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(HEADER_AVATAR_DP.dp).clip(style.shape)) { style.avatar(data.label) }
            Column(Modifier.weight(WEIGHT, fill = false).padding(horizontal = GAP.dp)) {
                singleLine(data.label.title, style.palette.title)
                if (keepsPresenceLine || subtitle.isNotEmpty()) {
                    singleLine(subtitle, style.palette.detail)
                }
            }
            PatienceIndicator(pips)
        }
        control(Icons.Phone, callDisabled, style, null)
        control(Icons.Video, videoDisabled, style, null)
        options()
    }
}

@Composable
private fun control(
    glyph: ImageVector,
    label: String,
    style: RowStyle,
    click: (() -> Unit)?,
) {
    val action = if (click == null) Modifier else Modifier.clickable(role = Role.Button, onClick = click)
    val icon =
        Modifier.size(TARGET.dp).then(action).clearAndSetSemantics {
            role = Role.Button
            contentDescription = label
            if (click == null) {
                disabled()
            } else {
                onClick {
                    click()
                    true
                }
            }
        }
    Box(icon, contentAlignment = Alignment.Center) { Icon(glyph, null, tint = style.palette.title.color) }
}
