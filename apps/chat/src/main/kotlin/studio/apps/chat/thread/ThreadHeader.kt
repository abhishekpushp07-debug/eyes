package studio.apps.chat.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.Skin
import studio.apps.chat.list.RowStyle
import studio.apps.chat.list.ThreadLabel
import studio.apps.chat.list.excerpt
import studio.apps.chat.proof.PatienceIndicator
import studio.apps.chat.proof.PatiencePips
import studio.apps.chat.rememberControlAction
import studio.apps.chat.timeline.HeaderDate
import studio.apps.chat.timeline.LocalHeaderDate
import studio.kernel.StoryDate
import studio.script.model.ThreadKind
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.reportPhoneHeader

private const val TARGET = 48
private const val DATE_LINES = 1
private const val PAD_SIDES = 2
private const val NO_ROOM = 0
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
    /** Two of [online], for the ear. */
    val again: String = online,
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
    val under = data.under(data.subtitle(skin, words, style.typing), skin, words)
    val keepsPresenceLine = skin.online && data.label.kind == ThreadKind.CHAT
    Row(Modifier.fillMaxWidth().reportPhoneHeader(), verticalAlignment = Alignment.CenterVertically) {
        control(Icons.Back, backLabel, style, this@threadHeader.back)
        val area =
            Modifier
                .weight(WEIGHT)
                .defaultMinSize(minHeight = TARGET.dp)
                .headerControl(words.heading(data.label.title, under.spoken), info, title = true)
        Row(area, verticalAlignment = Alignment.CenterVertically) {
            headerFace(data.label, style) {
                if (keepsPresenceLine || under.shown.isNotEmpty()) {
                    presenceText(under, style.palette.detail, rim = pips == null)
                }
            }
            PatienceIndicator(pips)
        }
        callControls(style)
        signSpoken(data.aloud(words), options)
    }
}

@Composable
internal fun RowScope.headerFace(
    label: ThreadLabel,
    style: RowStyle,
    name: @Composable (String) -> Unit = { excerpt(it, style.palette.title) },
    lines: @Composable () -> Unit,
) {
    Box(Modifier.size(HEADER_AVATAR_DP.dp).clip(style.shape)) { style.avatar(label) }
    Column(Modifier.weight(WEIGHT, fill = false).padding(horizontal = GAP.dp)) {
        name(label.title)
        lines()
    }
}

// Keep the same two targets, also while there is nobody to call. During a scroll their glyphs share the
// 48 dp header with the date, leaving every pixel of the history draggable.
@Composable
private fun HeaderActions.callControls(style: RowStyle) {
    val chip = LocalHeaderDate.current?.value
    val day = chip?.day
    Box(contentAlignment = Alignment.BottomCenter) {
        Row {
            val call = LocalHeaderCall.current
            control(Icons.Phone, call?.label ?: callDisabled, style, call?.place, raised = day != null)
            control(Icons.Video, videoDisabled, style, null, raised = day != null)
        }
        if (day != null) {
            BoxWithConstraints(Modifier.matchParentSize(), contentAlignment = Alignment.BottomCenter) {
                headerDay(chip, day, constraints)
            }
        }
    }
}

@Composable
private fun headerDay(
    chip: HeaderDate,
    day: StoryDate,
    bounds: Constraints,
) {
    val label = chip.format(day)
    val type = Studio.type.meta
    val dims = Studio.dimens
    val limit =
        with(LocalDensity.current) {
            // Reserve the raised icon and round each padding edge as the layout does.
            val icon = dims.space2.roundToPx() + dims.space16.roundToPx()
            val inset = dims.space2.roundToPx() + dims.outline.roundToPx() * PAD_SIDES
            Constraints(
                maxWidth = (bounds.maxWidth - dims.space4.roundToPx() * PAD_SIDES).coerceAtLeast(NO_ROOM),
                maxHeight = (bounds.maxHeight - icon - inset).coerceAtLeast(NO_ROOM),
            )
        }
    val measurer = rememberTextMeasurer()
    val shown =
        remember(label, day, type, measurer, limit) {
            val full = measurer.measure(label, type, maxLines = DATE_LINES, constraints = limit)
            // StoryDate.format is "day Mon year". The in-list date and speech retain the full label.
            if (full.hasVisualOverflow) day.format().substringBeforeLast(' ') else label
        }
    val speech = if (shown == label) Modifier else Modifier.semantics { contentDescription = label }
    Text(
        shown,
        Modifier
            .graphicsLayer { alpha = chip.opacity.value }
            .padding(bottom = dims.space2)
            .background(Studio.colors.pill, Studio.shapes.pill)
            .padding(horizontal = dims.space4, vertical = dims.outline)
            .then(speech),
        style = type,
        maxLines = DATE_LINES,
    )
}

@Composable
private fun control(
    glyph: ImageVector,
    label: String,
    style: RowStyle,
    click: (() -> Unit)?,
    raised: Boolean = false,
) {
    val icon = Modifier.size(TARGET.dp).headerControl(label, click)
    Box(icon, contentAlignment = Alignment.Center) {
        val image =
            if (raised) {
                Modifier.align(Alignment.TopCenter).padding(top = Studio.dimens.space2).size(Studio.dimens.space16)
            } else {
                Modifier
            }
        Icon(glyph, null, image, tint = style.palette.title.color)
    }
}

@Composable
private fun Modifier.headerControl(
    label: String,
    click: (() -> Unit)?,
    title: Boolean = false,
): Modifier {
    val active =
        click?.let {
            rememberControlAction {
                it()
                true
            }
        }
    val target =
        if (active == null) {
            this
        } else {
            semantics { onClick(action = active) }.clickable(role = Role.Button) { if (!active()) return@clickable }
        }
    return target.clearAndSetSemantics {
        if (title) heading()
        role = Role.Button
        contentDescription = label
        if (active == null) disabled()
    }
}
