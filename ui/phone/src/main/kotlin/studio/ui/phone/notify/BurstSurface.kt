package studio.ui.phone.notify

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.ui.phone.shell.ResumeAccess

private const val SHOWN = 1f
private const val HIDDEN = 0f
private const val GAP = 4
private const val INSET = 14
private const val CORNER = 18
private const val TITLE_LINES = 1
private const val DETAIL_LINES = 2

@Composable
internal fun burstSurface(
    rows: PersistentList<BurstLine>,
    palette: NoticePalette,
    motion: BannerMotion,
    sequence: Int? = null,
    onDismiss: ((Int) -> Boolean)? = null,
) {
    var previous by remember { mutableStateOf(rows) }
    val progress = remember { Animatable(if (rows.isEmpty()) HIDDEN else SHOWN) }
    LaunchedEffect(rows) {
        if (rows.isNotEmpty()) {
            previous = rows
            progress.animateTo(SHOWN, motion.spec)
        } else if (previous.isNotEmpty()) {
            progress.animateTo(HIDDEN, motion.spec)
            previous = persistentListOf()
        }
    }
    if (rows.isNotEmpty() || previous.isNotEmpty()) {
        // An empty stack can start a fade at zero opacity. Keep its space without publishing buttons.
        val visible by remember { derivedStateOf { progress.value > HIDDEN } }
        val owner = LocalLifecycleOwner.current
        val resumed = remember(owner) { ResumeAccess(owner.lifecycle) }.current
        val layer = Modifier.bannerPlacement(motion) { progress.value }
        Column(
            if (visible) layer else layer.clearAndSetSemantics {},
            verticalArrangement = Arrangement.spacedBy(GAP.dp),
        ) {
            val dismiss = onDismiss.takeIf { visible && rows.isNotEmpty() }
            for (row in rows.ifEmpty { previous }) {
                // Consecutive batches can have identical text and row indices.
                key(sequence, row.index) { burstRow(row, palette, resumed, dismiss) }
            }
        }
    }
}

@Composable
private fun burstRow(
    row: BurstLine,
    palette: NoticePalette,
    resumed: () -> Boolean,
    onDismiss: ((Int) -> Boolean)?,
) {
    val label = row.label
    val shape = RoundedCornerShape(CORNER.dp)
    val action =
        if (label != null && onDismiss != null && !noticeCovered()) {
            val press = remember { NoticePress() }
            val canTap = rememberTapGuard(row.index.toLong(), floating = true)

            fun dismiss(): Boolean {
                if (!resumed() || !canTap()) return false
                return onDismiss(row.index)
            }
            Modifier
                .clip(shape)
                .then(press.modifier)
                .semantics { onClick(action = ::dismiss) }
                .clickable(role = Role.Button) { if (!press.missed) dismiss() }
        } else {
            Modifier
        }
    val frame =
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = row.scale
                scaleY = row.scale
            }.background(palette.surface, shape)
            .then(action)
            .padding(INSET.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    Column(frame) {
        if (label != null) burstText(label, palette.title, TITLE_LINES)
        burstText(row.text, palette.detail, DETAIL_LINES)
    }
}

@Composable
private fun burstText(
    value: String,
    style: TextStyle,
    maxLines: Int,
) {
    val fullText = remember(value) { AnnotatedString(value) }
    noticePreview(value, style, maxLines, Modifier.semantics { text = fullText })
}
