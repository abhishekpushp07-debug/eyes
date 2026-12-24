package studio.ui.phone.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import studio.ui.kit.Studio
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.noticeCard
import studio.ui.phone.shell.LocalShadePull

private const val NO_INSERTION = 0
internal const val LOCK_DIM = 0.55f
private const val SIDE = 18
private const val TOP = 64
private const val FOOT = 28
private const val SPACE = 8
private const val SWIPE_DP = 48
private const val NO_TRAVEL = 0f
private const val SINGLE_COLUMN = 1
private const val EMPTY_WEIGHT = 1f

@Immutable
internal class LockHeading(
    val clock: TextStyle,
    val date: TextStyle,
    val unlockLabel: String = "Unlock",
)

@Stable
internal class LockStyle<C : Any>(
    val card: NoticeStyle<C>,
    val heading: LockHeading,
    val insertionMs: Int,
    val wallpaper: @Composable () -> Unit,
)

@Composable
internal fun <C : Any> lockSurface(
    screen: LockScreen<C>,
    style: LockStyle<C>,
    widgets: @Composable () -> Unit = { LocalWidgetRows.current?.let { widgetSlot(it, style.heading.date) } },
    decorate: (Long) -> Modifier = { Modifier },
    onUnlock: (Unlock<C>) -> Unit,
) {
    val shade = LocalShadePull.current
    val home: () -> Unit = { if (shade?.shown != true) onUnlock(Unlock.Home) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        style.wallpaper()
        val content =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = LOCK_DIM))
                .padding(start = SIDE.dp, end = SIDE.dp, top = TOP.dp, bottom = FOOT.dp)
        Column(content, horizontalAlignment = Alignment.CenterHorizontally) {
            if (screen.minute == null) {
                BasicText(
                    style.heading.unlockLabel,
                    Modifier.clickable(role = Role.Button, onClick = home).padding(Studio.dimens.space16),
                    style = style.heading.date,
                )
            }
            screen.clock?.let { BasicText(it, style = style.heading.clock) }
            screen.date?.let { BasicText(it, style = style.heading.date) }
            screen.lockText?.let { BasicText(it, style = style.heading.date) }
            Box(Modifier.weight(EMPTY_WEIGHT).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                unlockArea(Modifier.matchParentSize(), home)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    widgets()
                    lockRows(screen, style, decorate) { onUnlock(Unlock.Open(it)) }
                }
            }
        }
    }
}

@Composable
private fun unlockArea(
    modifier: Modifier,
    unlock: () -> Unit,
) {
    val latest by rememberUpdatedState(unlock)
    Box(
        modifier.fillMaxWidth().pointerInput(Unit) {
            var travel = NO_TRAVEL
            val threshold = SWIPE_DP.dp.toPx()
            detectVerticalDragGestures(
                onDragStart = { travel = NO_TRAVEL },
                onDragEnd = { if (travel <= -threshold) latest() },
                onVerticalDrag = { _, delta -> travel += delta },
            )
        },
    )
}

@Composable
private fun <C : Any> lockRows(
    screen: LockScreen<C>,
    style: LockStyle<C>,
    decorate: (Long) -> Modifier,
    open: (C) -> Unit,
) {
    val insertionSpec =
        Studio.motion.bannerIn.spec
            .takeIf { style.insertionMs > NO_INSERTION }
    var held by remember { mutableStateOf<List<NoticeGroup<C>>?>(null) }
    val latest by rememberUpdatedState(screen)
    val rows = held ?: screen.rows
    val list =
        Modifier
            .fillMaxWidth()
            .semantics { collectionInfo = CollectionInfo(rows.size, SINGLE_COLUMN) }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                            if (held == null) held = latest.rows
                        } else {
                            held = null
                        }
                    }
                }
            }
    LazyColumn(list, verticalArrangement = Arrangement.spacedBy(SPACE.dp, Alignment.Bottom)) {
        items(rows, key = { it.newest.seq }, contentType = { "notice" }) { group ->
            val insertion = Modifier.animateItem(fadeInSpec = insertionSpec, placementSpec = null)
            noticeCard(group, style.card, insertion.then(decorate(group.newest.seq))) { row ->
                if (latest.rows.any { it.newest.context == row.context }) open(row.context)
            }
        }
    }
}
