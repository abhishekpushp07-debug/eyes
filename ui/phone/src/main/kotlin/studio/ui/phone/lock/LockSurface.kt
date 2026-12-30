package studio.ui.phone.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import studio.ui.kit.Studio
import studio.ui.kit.layout.toEdges
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.lockCard
import studio.ui.phone.phone.LocalLockPlace
import studio.ui.phone.phone.LockPlace
import studio.ui.phone.shell.LocalShadePull
import kotlin.math.abs

private const val NO_INSERTION = 0
internal const val LOCK_DIM = 0.55f
private const val SIDE = 18
internal const val LOCK_TOP = 64
private const val FOOT = 28
private const val SPACE = 8
private const val NO_GAP = 0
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

/** The finger target, drag and unlock actions expire together even between frames. */
@Stable
private class LockInput<C : Any>(
    active: Boolean,
) {
    var active by mutableStateOf(active)
    var travel by mutableFloatStateOf(NO_TRAVEL)
    var held by mutableStateOf<List<NoticeGroup<C>>?>(null)
}

@Composable
internal fun <C : Any> lockSurface(
    screen: LockScreen<C>,
    style: LockStyle<C>,
    widgets: @Composable () -> Unit = { LocalWidgetRows.current?.let { widgetSlot(it, style.heading.date) } },
    decorate: (Long) -> Modifier = { Modifier },
    onUnlock: (Unlock<C>) -> Unit,
) {
    val shade = LocalShadePull.current
    val owner = LocalLifecycleOwner.current
    val interval = shade?.uncoveredInterval
    var current by remember(owner, shade, interval) {
        mutableStateOf(LockInput<C>(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)))
    }
    LifecycleResumeEffect(shade, interval, lifecycleOwner = owner) {
        if (!current.active) current = LockInput(true)
        onPauseOrDispose { current.active = false }
    }
    val input = current
    val home = {
        val allowed = input.active && (shade == null || (interval != null && shade.uncoveredInterval === interval))
        if (allowed) onUnlock(Unlock.Home)
        allowed
    }
    val latest by rememberUpdatedState(home)
    val page = Modifier.fillMaxSize().unlockSwipe(input) { latest() }
    Box(page) {
        lockGround(style.wallpaper)
        val content =
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = input.travel }
                .padding(start = SIDE.dp, end = SIDE.dp, top = LOCK_TOP.dp, bottom = FOOT.dp)
        Column(content, horizontalAlignment = Alignment.CenterHorizontally) {
            key(input) { style.heading.show(screen, home) }
            screen.lockText?.let { BasicText(it, style = style.heading.date) }
            // However many cards there are, the head, the widgets and the cards keep their distance.
            val below = Modifier.weight(EMPTY_WEIGHT).fillMaxWidth().padding(top = SPACE.dp)
            Box(below, contentAlignment = Alignment.BottomCenter) {
                val gap = if (screen.rows.isEmpty()) NO_GAP else SPACE
                Column(Modifier, Arrangement.spacedBy(gap.dp), Alignment.CenterHorizontally) {
                    widgets()
                    lockRows(screen, style, decorate, input) { onUnlock(Unlock.Open(it)) }
                }
            }
        }
    }
}

@Composable
internal fun lockGround(wallpaper: @Composable () -> Unit) {
    Box(Modifier.toEdges().fillMaxSize().background(Color.Black)) {
        wallpaper()
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = LOCK_DIM)))
    }
}

@Composable
private fun LockHeading.show(
    screen: LockScreen<*>,
    home: () -> Boolean,
) {
    val clockText = screen.clock
    val action = Modifier.semantics { onClick(unlockLabel, home) }
    val place = LocalLockPlace.current
    if (place != null) {
        DisposableEffect(place, home) {
            val lock = LockPlace.Lock(unlockLabel, home)
            place.stands(lock)
            onDispose { place.leaves(lock) }
        }
    }
    if (clockText == null) {
        BasicText(
            unlockLabel,
            action
                .clickable(role = Role.Button) { if (!home()) return@clickable }
                .padding(Studio.dimens.space16),
            style = date,
        )
    } else {
        val placed = if (place == null) action else action.onGloballyPositioned(place::clock)
        BasicText(clockText, placed, style = clock)
    }
    screen.date?.let { BasicText(it, style = date) }
}

/** Claim upward pulls before the notice list scrolls, leaving the original tap target intact until slop. */
private fun Modifier.unlockSwipe(
    input: LockInput<*>,
    unlock: () -> Boolean,
): Modifier =
    pointerInput(input) {
        val threshold = SWIPE_DP.dp.toPx()
        awaitEachGesture {
            val distance = trackPull { input.travel = it }
            input.travel = NO_TRAVEL
            if (distance >= threshold && !unlock()) return@awaitEachGesture
        }
    }

private suspend fun AwaitPointerEventScope.trackPull(move: (Float) -> Unit): Float {
    val down = awaitFirstDown(pass = PointerEventPass.Initial)
    var dragging = false
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.singleOrNull() ?: return NO_TRAVEL
        if (change.id != down.id || change.isConsumed) return NO_TRAVEL
        val delta = change.position - down.position
        if (-delta.y > maxOf(viewConfiguration.touchSlop, abs(delta.x))) dragging = true
        if (dragging) {
            change.consume()
            move(delta.y.coerceAtMost(NO_TRAVEL))
        }
        if (!change.pressed) return if (dragging) -delta.y else NO_TRAVEL
    }
}

@Composable
private fun <C : Any> lockRows(
    screen: LockScreen<C>,
    style: LockStyle<C>,
    decorate: (Long) -> Modifier,
    input: LockInput<C>,
    open: (C) -> Unit,
) {
    val insertionSpec =
        Studio.motion.bannerIn.spec
            .takeIf { style.insertionMs > NO_INSERTION }
    val latest by rememberUpdatedState(screen)
    val rows = input.held ?: screen.rows
    val list =
        Modifier
            .fillMaxWidth()
            .semantics { collectionInfo = CollectionInfo(rows.size, SINGLE_COLUMN) }
            .pointerInput(input) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                            if (input.held == null) input.held = latest.rows
                        } else {
                            input.held = null
                        }
                    }
                }
            }
    LazyColumn(list, verticalArrangement = Arrangement.spacedBy(SPACE.dp, Alignment.Bottom)) {
        items(rows, key = { it.newest.seq }, contentType = { "notice" }) { group ->
            val insertion = Modifier.animateItem(fadeInSpec = insertionSpec, placementSpec = null)
            key(input) {
                lockCard(group, style.card, insertion.then(decorate(group.newest.seq))) { row ->
                    if (input.active && latest.rows.any { it.newest.context == row.context }) open(row.context)
                }
            }
        }
    }
}
