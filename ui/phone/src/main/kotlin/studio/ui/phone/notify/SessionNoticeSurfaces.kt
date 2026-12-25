package studio.ui.phone.notify

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.ui.kit.a11y.screenReaderOn
import studio.ui.phone.lock.ColdOpen
import studio.ui.phone.lock.LocalWidgetRows
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.lock.Recap
import studio.ui.phone.lock.Unlock
import studio.ui.phone.lock.coldOpenSurface
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.lock.recapSurface

private const val START = 0L
private const val OPAQUE = 1f

private data class LockPanel(
    val playback: Long,
    val opening: ColdOpen<NoticeTarget>?,
    val lock: LockScreen<NoticeTarget>?,
    val recap: Recap<NoticeTarget>?,
)

private data class AlertPanel(
    val playback: Long,
    val banner: Arrival<NoticeTarget>?,
    val leading: Leading<NoticeTarget>,
    val burst: BurstFrame?,
)

/** Mount in the full phone column. The caller routes the context and reports screen focus. */
@Composable
internal fun sessionLock(
    notices: SessionNotices,
    style: LockStyle<NoticeTarget>,
    earlierLabel: String,
    open: (Ctx) -> Unit,
    home: () -> Unit,
) {
    notices.sessionLock(style, earlierLabel, open, null, home)
}

@Composable
internal fun SessionNotices.sessionLock(
    style: LockStyle<NoticeTarget>,
    earlierLabel: String,
    open: (Ctx) -> Unit,
    minute: State<StoryInstant?>?,
    home: () -> Unit,
) {
    withLockWidgets(this) {
        val frame = state.collectAsState()
        val panel =
            remember {
                derivedStateOf { frame.value.run { LockPanel(playback, opening, lock, recap) } }
            }
        val current = panel.value
        val playback = current.playback
        key(playback) {
            val unlock = { unlockHome(playback, home) }
            when {
                current.recap != null -> {
                    recapSurface(current.recap, style, earlierLabel) { leaveRecap(playback) }
                }

                current.opening != null -> {
                    val opening = current.opening.copy(firstMinute = minute?.value ?: current.opening.firstMinute)
                    coldOpenSurface(opening, openingTime(opening), style, unlock) { step ->
                        step.routeAndFocus?.let { tap(playback, it, open) }
                    }
                }

                current.lock != null -> {
                    val lock = current.lock.copy(minute = minute?.value ?: current.lock.minute)
                    lockSurface(lock, style) { action ->
                        when (action) {
                            Unlock.Home -> unlock()
                            is Unlock.Open -> tap(playback, action.context, open)
                        }
                    }
                }
            }
        }
    }
}

/** Drive only the darkness in front of the lock. Arrival, nudge and clock changes must not restart the fade. */
@Composable
private fun openingTime(opening: ColdOpen<NoticeTarget>): State<Long> {
    val elapsed = remember { mutableLongStateOf(START) }
    LaunchedEffect(Unit) {
        val first = withFrameMillis { it }
        while (opening.alpha(elapsed.longValue) < OPAQUE) {
            elapsed.longValue = withFrameMillis { it - first }
        }
    }
    return elapsed
}

/** Mount below the status bar. Hidden surfaces must not expose a second action during lock or recap. */
@Composable
internal fun sessionAlerts(
    notices: SessionNotices,
    style: NoticeStyle<NoticeTarget>,
    motion: BannerMotion,
    leadingLabel: String,
    open: (Ctx) -> Unit,
) {
    sessionAlerts(notices, style, motion, AlertLabel(leadingLabel, style.description), open)
}

@Stable
internal class AlertLabel(
    val text: String,
    val description: (Arrival<NoticeTarget>) -> String,
    val turn: String = "Your turn",
)

internal class AlertContents(
    val homeDot: Boolean = false,
    val pill: @Composable () -> Unit = {},
    val transient: @Composable () -> Unit = {},
)

private val AlertPanel.showsPill: Boolean
    get() = leading.pill != null && banner == null && burst == null

private fun NoticeFrame.alertPanel(): AlertPanel? =
    if (opening == null && lock == null && recap == null) AlertPanel(playback, center.banner, leading, burst) else null

/** A persistent pill should announce the sender without repeating the banner preview. */
@Composable
internal fun sessionAlerts(
    notices: SessionNotices,
    style: NoticeStyle<NoticeTarget>,
    motion: BannerMotion,
    pillLabel: AlertLabel,
    open: (Ctx) -> Unit,
) {
    val alerts = sessionAlertContents(notices, style, motion, pillLabel, open)
    alerts.pill()
    alerts.transient()
}

@Composable
internal fun sessionAlertContents(
    notices: SessionNotices,
    style: NoticeStyle<NoticeTarget>,
    motion: BannerMotion,
    pillLabel: AlertLabel,
    open: (Ctx) -> Unit,
): AlertContents {
    val frame = notices.state.collectAsState()
    val visible = remember(frame) { derivedStateOf { frame.value.alertPanel() } }
    val current = visible.value ?: return AlertContents()
    val playback = current.playback
    val showPill = current.showsPill
    val pill: @Composable () -> Unit = {
        if (showPill) {
            key(playback) {
                mountedLeadingPill(
                    current.leading,
                    style,
                    pillLabel,
                    motion.reduceMotion,
                ) { notices.tap(playback, it, open) }
            }
        }
    }
    val transient: @Composable () -> Unit = {
        key(playback) {
            val burst = current.burst
            burstSurface(burst?.lines ?: persistentListOf(), style.palette, motion) {
                if (burst != null) notices.tap(playback, NoticeTarget.DismissBurst(burst.sequence), open)
            }
            if (current.burst == null && !showPill) {
                val focus = bannerFocusModifier(notices, playback, current.banner?.seq)
                bannerOverlay(rememberUpdatedState(current.banner), style, motion, focus) { action ->
                    when (action) {
                        is BannerAction.Open -> notices.tap(playback, action.context, open)
                        is BannerAction.DismissOverlay -> notices.dismissBanner(playback, action.seq)
                    }
                }
            }
        }
    }
    return AlertContents(current.leading.homeDot, pill, transient)
}

@Composable
private fun bannerFocusModifier(
    notices: SessionNotices,
    playback: Long,
    seq: Long?,
): Modifier {
    if (seq == null) return Modifier
    // Android tells no app where a screen reader rests. While one is on, a banner stays until it is answered.
    val reader = screenReaderOn()
    DisposableEffect(notices, playback, seq, reader) {
        if (reader) notices.bannerFocus(playback, seq, true)
        onDispose { notices.bannerFocus(playback, seq, false) }
    }
    return Modifier.onFocusChanged { notices.bannerFocus(playback, seq, reader || it.hasFocus) }
}

/** A long pause can end on an unlocked route. Keep it out of focus and the accessibility tree until resume. */
@Composable
internal fun sessionRecap(
    notices: SessionNotices,
    theme: NoticeTheme,
    page: @Composable () -> Unit,
) {
    val updates = remember(notices) { notices.state.map { it.recap }.distinctUntilChanged() }
    val recap = updates.collectAsState(notices.state.value.recap).value
    if (recap == null) {
        page()
    } else {
        val playback = remember(recap) { notices.state.value.playback }
        BackHandler {}
        withLockWidgets(notices) {
            recapSurface(recap, theme.lock, theme.earlier) { notices.leaveRecap(playback) }
        }
    }
}

@Composable
private fun withLockWidgets(
    notices: SessionNotices,
    content: @Composable () -> Unit,
) {
    key(notices) {
        val rows = notices.widgets
        if (rows == null) {
            content()
        } else {
            CompositionLocalProvider(LocalWidgetRows provides rows.collectAsState(emptyList()), content = content)
        }
    }
}
