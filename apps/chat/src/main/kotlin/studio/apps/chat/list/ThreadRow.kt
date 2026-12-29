package studio.apps.chat.list

import android.icu.text.BreakIterator
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.PressBounds
import studio.apps.chat.timeline.readTick
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.icons.Icons

internal const val ROW_HEIGHT_DP = 84
internal const val AVATAR_DP = 48
private const val SIDE = 16
private const val GAP = 12
private const val DETAIL_GAP = 4

// Two fallback-font lines need 48 + 44 px at mdpi and double text. Allow for density rounding.
private const val LABEL_BAND = 48
private const val RECEIPT_ICON_DP = 16
private const val BADGE = 22
private const val WAITS_DP = 10
private const val BADGE_PAD = 6
private const val ONE = 1
private const val ZERO = 0
private const val WEIGHT = 1f

internal enum class Receipt {
    SENT,
    DELIVERED,
    READ,
    ;

    val icon get() = if (this == SENT) Icons.Check else Icons.DoubleCheck
}

@Immutable
internal data class ThreadLabel(
    val id: ThreadId,
    val kind: ThreadKind,
    val title: String,
    val avatar: AssetId? = null,
    val mention: String? = null,
) {
    fun describe(base: String): String = mention?.let { "$base, @$it" } ?: base
}

@Immutable
@Suppress("LongParameterList")
internal data class ThreadRowData(
    val label: ThreadLabel,
    val preview: String,
    val stamp: String,
    val unread: Int,
    val receipt: Receipt? = null,
    /** So many of the unread ones were opened on another device. */
    val opened: Int = 0,
    /** Something waits for him here that is no message. */
    val waits: Boolean = false,
) {
    val marked: Boolean get() = waits || unread > ZERO
}

@Immutable
internal data class RowPalette(
    val title: TextStyle,
    val detail: TextStyle,
    val meta: TextStyle,
    val accent: Color,
    val onAccent: Color,
)

@Stable
internal class RowStyle(
    val palette: RowPalette,
    val avatar: @Composable (ThreadLabel) -> Unit,
    val typing: String,
    val describe: (ThreadRowData, String) -> String,
    val shape: Shape = CircleShape,
)

internal val LocalPreviewLine =
    staticCompositionLocalOf<@Composable (ThreadId, String, TextStyle) -> Unit> {
        { _, text, style -> excerpt(text, style) }
    }

internal val LocalRowPadding = staticCompositionLocalOf { PaddingValues(horizontal = SIDE.dp) }

internal val LocalBadgeEffect = staticCompositionLocalOf<@Composable (Int) -> Modifier> { { Modifier } }

internal class RowActions(
    val open: (ThreadId) -> Unit,
    val menu: ((ThreadId) -> Unit)? = null,
    val active: () -> Boolean = { true },
) {
    fun perform(
        id: ThreadId,
        action: (ThreadId) -> Unit,
    ): Boolean {
        if (!active()) return false
        action(id)
        return true
    }
}

@Composable
internal fun threadRow(
    data: ThreadRowData,
    typing: State<Boolean>,
    style: RowStyle,
    actions: RowActions,
    modifier: Modifier = Modifier,
) {
    val skin = LocalChatSkin.current
    val row = if (data.receipt == null) data else skin.row(data)
    val signal = typing.takeIf { skin.typing && data.label.kind != ThreadKind.ARCHIVE }
    val id = data.label.id
    val press = remember(id) { PressBounds() }
    val tap = remember(actions, id, press) { { if (press.accepts()) actions.perform(id, actions.open) } }
    val menu =
        remember(actions, id, press) {
            actions.menu?.let { callback -> { if (press.accepts()) actions.perform(id, callback) } }
        }
    val item =
        modifier
            .fillMaxWidth()
            .height(maxOf(ROW_HEIGHT_DP.dp, (LABEL_BAND * LocalDensity.current.fontScale + DETAIL_GAP).dp))
            // Expose the row's callbacks instead of retaining the clickable node after detachment.
            .clearAndSetSemantics {
                val preview = if (signal?.value == true) style.typing else row.preview
                contentDescription = row.label.describe(style.describe(row, preview))
                role = Role.Button
                onClick { actions.perform(id, actions.open) }
                actions.menu?.let { callback -> onLongClick { actions.perform(id, callback) } }
            }.then(press.modifier)
            .combinedClickable(role = Role.Button, onClick = tap, onLongClick = menu, hapticFeedbackEnabled = false)
            .padding(LocalRowPadding.current)
    val palette = style.palette
    val title = if (data.marked) palette.title.copy(fontWeight = FontWeight.SemiBold) else palette.title
    Row(item, Arrangement.spacedBy(GAP.dp), Alignment.CenterVertically) {
        Box(Modifier.size(AVATAR_DP.dp).clip(style.shape), contentAlignment = Alignment.Center) {
            style.avatar(data.label)
        }
        Column(Modifier.weight(WEIGHT), Arrangement.spacedBy(DETAIL_GAP.dp)) {
            excerpt(data.label.title, title)
            preview(row, signal, style)
        }
        stamp(data, palette)
    }
}

@Composable
private fun preview(
    data: ThreadRowData,
    typing: State<Boolean>?,
    style: RowStyle,
) {
    val palette = style.palette
    if (typing?.value == true) {
        LocalPreviewLine.current(data.label.id, style.typing, palette.detail.copy(color = palette.accent))
    } else {
        Row(
            horizontalArrangement = Arrangement.spacedBy(DETAIL_GAP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            data.receipt?.let { receipt ->
                val tint =
                    if (receipt ==
                        Receipt.READ
                    ) {
                        Studio.colors.readTick(Studio.colors.surface0)
                    } else {
                        palette.detail.color
                    }
                Icon(receipt.icon, null, Modifier.size(RECEIPT_ICON_DP.dp), tint)
            }
            LocalPreviewLine.current(data.label.id, data.preview, palette.detail)
        }
    }
}

@Composable
private fun stamp(
    data: ThreadRowData,
    palette: RowPalette,
) {
    val accent = data.marked
    val effect = LocalBadgeEffect.current(data.unread)
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(DETAIL_GAP.dp)) {
        singleLine(data.stamp, if (accent) palette.meta.copy(color = palette.accent) else palette.meta)
        if (accent && data.unread == ZERO) {
            Box(Modifier.size(BADGE.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(WAITS_DP.dp).background(palette.accent, CircleShape))
            }
        } else if (accent) {
            val badge =
                effect
                    .defaultMinSize(BADGE.dp, BADGE.dp)
                    .unreadBadge(data.opened > ZERO, palette)
                    .padding(horizontal = BADGE_PAD.dp)
            Row(
                horizontalArrangement = Arrangement.spacedBy(DETAIL_GAP.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (data.label.mention != null) singleLine("@", palette.meta.copy(color = palette.accent))
                Box(badge, contentAlignment = Alignment.Center) {
                    singleLine(data.unread.toString(), palette.badgeText(data.opened > ZERO))
                }
            }
        }
    }
}

@Composable
internal fun singleLine(
    text: String,
    style: TextStyle,
) {
    BasicText(text, style = style, maxLines = ONE, overflow = TextOverflow.Ellipsis)
}

/** Use the width left by the avatar, receipt and stamp. The row still speaks the original text. */
@Composable
internal fun excerpt(
    text: String,
    style: TextStyle,
) {
    val measurer = rememberTextMeasurer(cacheSize = ZERO)
    BoxWithConstraints {
        val width = constraints.maxWidth
        val shown =
            remember(text, style, width, measurer) {
                measurer.fitExcerpt(text, style, width)
            }
        singleLine(shown, style)
    }
}

internal fun TextMeasurer.fitExcerpt(
    text: String,
    style: TextStyle,
    width: Int,
): String {
    val line =
        measure(
            text,
            style,
            overflow = TextOverflow.Ellipsis,
            maxLines = ONE,
            constraints = Constraints(maxWidth = width),
        )
    if (!line.isLineEllipsized(ZERO)) return text

    // Joining scripts can reshape the final letter when the rest of its word is removed.
    val characters = BreakIterator.getCharacterInstance()
    characters.setText(text)
    var end = line.getLineEnd(ZERO, visibleEnd = true)
    if (!characters.isBoundary(end)) end = characters.preceding(end)
    var candidate = text.take(end) + "…"
    while (end > ZERO && measure(candidate, style, maxLines = ONE).size.width > width) {
        end = characters.preceding(end)
        candidate = text.take(end) + "…"
    }
    return candidate
}
