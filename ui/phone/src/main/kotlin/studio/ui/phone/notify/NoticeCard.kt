package studio.ui.phone.notify

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.ui.phone.shell.LocalShadePull

private const val CARD_RADIUS = 20
private const val CARD_INSET = 14
private const val GAP = 12
private const val MIN_HEIGHT = 64
private const val FILL = 1f
private const val SINGLE = 1
private const val PREVIEW_LINES = 2

@Immutable
internal data class NoticePalette(
    val surface: Color,
    val title: TextStyle,
    val detail: TextStyle,
    val count: TextStyle,
)

@Stable
internal class NoticeStyle<C : Any>(
    val palette: NoticePalette,
    val icon: @Composable (Arrival<C>) -> Unit,
    val description: (Arrival<C>) -> String,
)

/** All surfaces share the same measured two-line card. The host resolves icons and localized actions. */
@Composable
internal fun <C : Any> noticeCard(
    group: NoticeGroup<C>,
    style: NoticeStyle<C>,
    modifier: Modifier = Modifier,
    announce: Boolean = false,
    onTap: ((Arrival<C>) -> Unit)?,
) {
    val row = group.newest
    val palette = style.palette
    val description = style.description(row)
    val shape = RoundedCornerShape(CARD_RADIUS.dp)
    // Hiding semantics does not revoke an action already held by an accessibility service.
    val shade = LocalShadePull.current
    val action =
        if (onTap == null) {
            Modifier
        } else {
            Modifier.clickable(role = Role.Button) { if (shade?.shown != true) onTap(row) }
        }
    // A floating alert grows with its type. Keep compact list and lock rows at their ordinary inset.
    val inset = CARD_INSET.dp
    val vertical = if (announce) with(LocalDensity.current) { maxOf(inset, CARD_INSET.sp.toDp()) } else inset
    val card =
        modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = MIN_HEIGHT.dp)
            .clip(shape)
            .background(palette.surface)
            .clearAndSetSemantics {
                contentDescription = description
                if (announce) liveRegion = LiveRegionMode.Polite
                if (onTap != null) {
                    role = Role.Button
                    onClick {
                        if (shade?.shown == true) return@onClick false
                        onTap(row)
                        true
                    }
                }
            }.then(action)
            .padding(horizontal = inset, vertical = vertical)
    Row(card, Arrangement.spacedBy(GAP.dp), Alignment.CenterVertically) {
        Box { style.icon(row) }
        Column(Modifier.weight(FILL)) {
            BasicText(row.sender, style = palette.title, maxLines = SINGLE, overflow = TextOverflow.Ellipsis)
            BasicText(row.preview, style = palette.detail, maxLines = PREVIEW_LINES, overflow = TextOverflow.Ellipsis)
        }
        if (group.count > SINGLE) BasicText(group.count.toString(), style = palette.count)
    }
}
