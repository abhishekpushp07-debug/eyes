package studio.ui.phone.notify

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.world.Ctx
import studio.kernel.StoryInstant
import studio.ui.phone.examine.LocalShutPhone
import studio.ui.phone.lock.ColdOpen
import studio.ui.phone.lock.LocalWidgetRows
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.lock.Recap
import studio.ui.phone.lock.Unlock
import studio.ui.phone.lock.blockEndingTouches
import studio.ui.phone.lock.coldOpenSurface
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.lock.recapSurface
import studio.ui.phone.shell.LocalPhoneTitle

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
            val shut = LocalShutPhone.current
            when {
                current.recap != null -> {
                    recapSurface(current.recap, style, earlierLabel) { leaveRecap(playback) }
                }

                shut != null -> {
                    shut.glass(unlock)
                }

                current.opening != null -> {
                    val opening = current.opening.copy(firstMinute = minute.or(current.opening.firstMinute))
                    coldOpenSurface(opening, openingTime(opening), style, unlock) { step ->
                        step.routeAndFocus?.let { tap(playback, it, open) }
                    }
                }

                current.lock != null -> {
                    val lock = current.lock.copy(minute = minute.or(current.lock.minute))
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

/** Without a running clock the lock shows the minute that it was made with. */
private fun State<StoryInstant?>?.or(fixed: StoryInstant?): StoryInstant? = if (this == null) fixed else value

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

private fun SessionNotices.bannerAccess(playback: Long) =
    BannerAccess(
        focus = { seq, active -> bannerFocus(playback, seq, active) },
        active = { seq, allowExit -> acceptsBanner(playback, seq, allowExit) },
    )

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
    val current = visible.value?.takeIf { LocalShutPhone.current == null } ?: return AlertContents()
    val playback = current.playback
    val pill: @Composable () -> Unit = {
        if (current.showsPill) {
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
            burstSurface(burst?.lines ?: persistentListOf(), style.palette, motion, burst?.sequence) { index ->
                burst != null && notices.dismissBurst(playback, burst.sequence, index)
            }
            if (burst == null && !current.showsPill) {
                bannerOverlay(
                    rememberUpdatedState(current.banner),
                    style,
                    motion,
                    notices.bannerAccess(playback),
                ) { action ->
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

/**
 * A long pause can end on an unlocked route. The page stays as he left it, with the line he was reading and a question that
 * is still open. Until he resumes it is out of focus and out of the accessibility tree, and it counts nothing as read.
 */
@Composable
internal fun sessionRecap(
    notices: SessionNotices,
    theme: NoticeTheme,
    page: @Composable () -> Unit,
) {
    val updates = remember(notices) { notices.state.map { it.recap }.distinctUntilChanged() }
    val recap = updates.collectAsState(notices.state.value.recap).value
    // An owner of its own wakes some frames late, and his first swipe would go to a lock that does not listen yet.
    val awake = LocalLifecycleOwner.current
    val asleep = rememberLifecycleOwner(Lifecycle.State.CREATED)
    Box(Modifier.fillMaxSize()) {
        val behind = if (recap == null) Modifier else Modifier.clearAndSetSemantics { }.drawWithContent { }
        Box(Modifier.fillMaxSize().then(behind)) {
            CompositionLocalProvider(LocalLifecycleOwner provides if (recap == null) awake else asleep, content = page)
        }
        if (recap != null) {
            val playback = remember(recap) { notices.state.value.playback }
            blockEndingTouches()
            BackHandler {}
            withLockWidgets(notices) {
                recapSurface(recap, theme.lock, theme.earlier) { notices.leaveRecap(playback) }
            }
        }
    }
}

@Composable
private fun withLockWidgets(
    notices: SessionNotices,
    content: @Composable () -> Unit,
) {
    key(notices) {
        val phone = LocalPhoneTitle.current
        val rows = remember(phone) { notices.widgets(phone) }
        if (rows == null) {
            content()
        } else {
            CompositionLocalProvider(LocalWidgetRows provides rows.collectAsState(emptyList()), content = content)
        }
    }
}
