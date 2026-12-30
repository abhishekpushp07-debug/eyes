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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.ui.kit.effects.glass
import studio.ui.phone.shell.LocalAlertAccess
import studio.ui.phone.shell.LocalNoticePlaced
import studio.ui.phone.shell.LocalShadePull
import studio.ui.phone.shell.ResumeAccess
import studio.ui.phone.shell.rememberPageAccess

private const val LOCK_GLASS = 1
private const val CARD_RADIUS = 20
private const val CARD_INSET = 14
private const val GAP = 12
private const val MIN_HEIGHT = 64
private const val FILL = 1f
private const val SINGLE = 1
private const val NONE = 0

internal enum class NoticeLayout { PREVIEW, ENDING, ENDING_WITH_AVATAR }

@Immutable
internal data class NoticePalette(
    val surface: Color,
    val title: TextStyle,
    val detail: TextStyle,
    val count: TextStyle,
    val layout: NoticeLayout = NoticeLayout.PREVIEW,
) {
    @Composable
    fun message(row: Arrival<*>) {
        if (layout != NoticeLayout.PREVIEW) {
            BasicText(row.sender, style = title)
            BasicText(row.preview, style = detail)
        } else {
            noticePreview(row.sender, title, maxLines = SINGLE)
            // The first line of an app from outside is its heading. What it is about has as much room as a message.
            val heading = if (row.context is NoticeTarget.External) SINGLE else NONE
            noticePreview(row.preview, detail, heading + Previews.MAX_LINES)
        }
    }
}

@Stable
internal class NoticeStyle<C : Any>(
    val palette: NoticePalette,
    val icon: @Composable (Arrival<C>) -> Unit,
    val description: (Arrival<C>) -> String,
)

/** Other surfaces preview a message. The final lock is the only place to read its entire text. */
@Composable
internal fun <C : Any> noticeCard(
    group: NoticeGroup<C>,
    style: NoticeStyle<C>,
    modifier: Modifier = Modifier,
    announce: Boolean = false,
    onTap: ((Arrival<C>) -> Unit)?,
) {
    val card = modifier.cardFrame().background(style.palette.surface)
    noticeContent(group, style, card, announce, onTap?.let { group.action(it) })
}

@Composable
internal fun <C : Any> bannerCard(
    row: Arrival<C>,
    style: NoticeStyle<C>,
    modifier: Modifier,
    open: () -> Boolean,
) {
    val card = modifier.cardFrame().background(style.palette.surface)
    noticeContent(NoticeGroup(row, SINGLE), style, card, true, open)
}

@Composable
internal fun <C : Any> lockCard(
    group: NoticeGroup<C>,
    style: NoticeStyle<C>,
    modifier: Modifier,
    onTap: (Arrival<C>) -> Unit,
) {
    val card = modifier.cardFrame().glass(LOCK_GLASS, style.palette.surface)
    val owner = LocalLifecycleOwner.current
    val resumed = remember(owner) { ResumeAccess(owner.lifecycle) }.current
    val action = group.action(onTap)
    noticeContent(group, style, card, false) { resumed() && action() }
}

private fun <C : Any> NoticeGroup<C>.action(onTap: (Arrival<C>) -> Unit): () -> Boolean =
    {
        onTap(newest)
        true
    }

private fun Modifier.cardFrame(): Modifier =
    fillMaxWidth()
        .defaultMinSize(minHeight = MIN_HEIGHT.dp)
        .clip(RoundedCornerShape(CARD_RADIUS.dp))

@Composable
private fun <C : Any> noticeContent(
    group: NoticeGroup<C>,
    style: NoticeStyle<C>,
    modifier: Modifier,
    announce: Boolean,
    onTap: (() -> Boolean)?,
) {
    val row = group.newest
    val description = style.description(row)
    // Hiding semantics does not revoke an action already held by an accessibility service.
    val floating = announce && onTap != null
    val canTap = rememberTapGuard(row.seq, floating)
    val action =
        if (onTap == null) {
            Modifier
        } else {
            Modifier.clickable(role = Role.Button) { if (!canTap() || !onTap()) return@clickable }
        }
    val card =
        modifier
            .clearAndSetSemantics {
                contentDescription = description
                if (group.count > SINGLE) stateDescription = group.count.toString()
                if (announce) liveRegion = LiveRegionMode.Polite
                if (onTap != null) {
                    role = Role.Button
                    onClick { canTap() && onTap() }
                }
            }.then(action)
    noticeBody(group, style, card, floating)
}

/** Keep the exact text and insets for measuring a declined slot, without input or announcements. */
@Composable
internal fun <C : Any> measureBanner(
    row: Arrival<C>,
    style: NoticeStyle<C>,
    modifier: Modifier,
) {
    val card = modifier.cardFrame().background(style.palette.surface).clearAndSetSemantics {}
    noticeBody(NoticeGroup(row, SINGLE), style, card, floating = true)
}

@Composable
private fun <C : Any> noticeBody(
    group: NoticeGroup<C>,
    style: NoticeStyle<C>,
    frame: Modifier,
    floating: Boolean,
) {
    val row = group.newest
    val palette = style.palette
    val card = frame.padding(horizontal = CARD_INSET.dp, vertical = verticalInset(floating))
    val alignment = if (palette.layout == NoticeLayout.ENDING_WITH_AVATAR) Alignment.Top else Alignment.CenterVertically
    Row(card, Arrangement.spacedBy(GAP.dp), alignment) {
        Box { style.icon(row) }
        Column(Modifier.weight(FILL)) { palette.message(row) }
        if (group.count > SINGLE) BasicText(group.count.toString(), style = palette.count)
    }
}

@Composable
internal fun noticeCovered(): Boolean =
    !LocalAlertAccess.current() || LocalNoticePlaced.current?.value == false || LocalShadePull.current?.shown == true

private class AlertLifetime {
    var retired = false
}

/** Exit remains interactive until the row leaves composition or a different sequence replaces it. */
@Composable
internal fun rememberTapGuard(
    seq: Long,
    floating: Boolean,
): () -> Boolean {
    val placed = if (floating) LocalNoticePlaced.current else null
    val allowed = LocalAlertAccess.current
    val access = rememberPageAccess()
    val alert = if (floating) remember(seq) { AlertLifetime() } else null
    if (alert != null) DisposableEffect(alert) { onDispose { alert.retired = true } }
    return { allowed() && placed?.value != false && access?.invoke() == true && alert?.retired != true }
}

/** Only interactive alerts float above the launcher. List rows and the ending keep their usual inset. */
@Composable
private fun verticalInset(floating: Boolean): Dp {
    val inset = CARD_INSET.dp
    if (!floating) return inset
    return with(LocalDensity.current) { maxOf(inset, CARD_INSET.sp.toDp()) }
}
