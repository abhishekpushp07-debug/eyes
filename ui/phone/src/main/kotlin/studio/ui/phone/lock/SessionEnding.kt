package studio.ui.phone.lock

import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.pack.TitlePack
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.layout.toEdges
import studio.ui.phone.glass.LocalGlass
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.Ringer
import studio.ui.phone.notify.Situation
import studio.ui.phone.notify.pattern
import studio.ui.phone.notify.token
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneSession
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shell.StoryPhone

private const val START = 0L

private class EndingHost(
    val title: () -> TitlePack,
    val arrived: () -> Unit,
)

private val LocalEndingHost = staticCompositionLocalOf<EndingHost?> { null }

/** Tie each ending to the installed pack and the same locked-message policy as the rest of this phone. */
@Composable
public fun EpisodePhone(
    installation: PhoneInstallation,
    image: () -> ImageBitmap?,
    emit: (String) -> Unit,
    leave: () -> Unit,
    overrides: ShellCueOverrides,
) {
    val context = LocalContext.current
    val haptic by rememberUpdatedState(LocalHapticPlayer.current)
    val fallback by rememberUpdatedState(LocalHapticFeedback.current)
    val sound by rememberUpdatedState(emit)
    val host =
        remember(installation, overrides, context) {
            val audio = context.getSystemService(AudioManager::class.java)
            EndingHost(installation::title) {
                val ringer =
                    when (audio?.ringerMode) {
                        AudioManager.RINGER_MODE_NORMAL -> Ringer.NORMAL
                        AudioManager.RINGER_MODE_VIBRATE -> Ringer.VIBRATE
                        else -> Ringer.SILENT
                    }
                val cues = installation.cues ?: overrides
                val cue = cues.notifications.resolve(NoticeKind.DIRECT, Situation.LOCKED, ringer)
                cue.sound?.let { sound(it.token) }
                cue.haptic?.let {
                    haptic?.invoke(it.pattern) ?: fallback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
            }
        }
    CompositionLocalProvider(LocalEndingHost provides host) {
        StoryPhone(installation, image, emit, leave, overrides)
    }
}

@Stable
internal class EndingPresentation(
    val style: LockStyle<Unit>,
    val sender: String,
    val continueLabel: String,
    val motion: SleepWake,
) {
    fun begin(
        snapshot: SessionState,
        title: TitlePack?,
    ): EndingStep<Unit>? = snapshot.director.beginEnding(START, motion, sender, snapshot.view.storyClock, title)
}

private data class EndingWindow(
    val playback: Long?,
    val readingHold: Boolean,
)

// The last visible message remains on screen during the director's end hold. A mid-story hold
// still belongs to the ordinary phone and never arms the ending input barrier.
private fun SessionState.endingWindow(): EndingWindow =
    EndingWindow(
        endingRun(),
        status == SessionStatus.PLAYING && director.ending == null && view.ended &&
            !director.locked && (director.mode == DirectorMode.HOLDING || director.mode == DirectorMode.PAUSED),
    )

private fun SessionState.endingRun(): Long? =
    playback.takeIf {
        director.ending != null && (status == SessionStatus.PLAYING || status == SessionStatus.EPISODE_ENDED)
    }

/** Keep elapsed time only while the ending is displayed. Each newly mounted stage owns its first frame. */
private class VisibleEnding(
    val playback: Long,
    first: EndingStep<Unit>,
    private val motion: SleepWake,
) {
    var current by mutableStateOf(first.state)
        private set
    val layer = mutableStateOf(motion.sleep(START))
    private var elapsed = START
    private var lastCue: EndingStage? = null

    fun announce(
        stage: EndingStage,
        event: (EndingStage) -> Unit,
    ) {
        if (stage != current.stage || stage == lastCue) return
        if (stage == EndingStage.SLEEP || stage == EndingStage.HELD) {
            lastCue = stage
            event(stage)
        }
    }

    suspend fun playStage(session: TitleSession) {
        val stage = current.stage
        if (current.deadlineMs() == null) return
        var prior = withFrameMillis { it }
        while (current.stage == stage) {
            val frame = withFrameMillis { it }
            val snapshot = session.state.value
            if (snapshot.endingRun() != playback) return
            if (snapshot.director.mode != DirectorMode.PAUSED) {
                elapsed += (frame - prior).coerceAtLeast(START)
                show(snapshot)
            }
            prior = frame
        }
    }

    private fun show(snapshot: SessionState) {
        val local = elapsed - current.enteredMs
        layer.value =
            when (current.stage) {
                EndingStage.SLEEP -> motion.sleep(local)
                EndingStage.WAKE -> motion.wake(local)
                EndingStage.HELD -> motion.wake(motion.arrivalMs + local)
                else -> layer.value
            }
        current = current.advance(snapshot.director, elapsed).state
    }

    fun finish(
        snapshot: SessionState,
        returnToTitle: () -> Unit,
    ) {
        if (snapshot.status != SessionStatus.EPISODE_ENDED || snapshot.endingRun() != playback) return
        val step = current.continueTap()
        if (!step.completeAndReturnToTitle) return
        current = step.state
        returnToTitle()
    }
}

/** The caller supplies the localized episode label and owns navigation back to its title page. */
@Composable
internal fun sessionEnding(
    source: PhoneSession,
    presentation: EndingPresentation,
    transition: (EndingStage) -> Unit,
    returnToTitle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val session = source.owner
    val host = LocalEndingHost.current
    val signal = remember(session) { session.state.map { it.endingWindow() }.distinctUntilChanged() }
    val window by signal.collectAsState(session.state.value.endingWindow())
    val playback = window.playback
    val latest by rememberUpdatedState(content)
    val screen = remember(session) { movableContentOf { latest() } }
    val run =
        remember(session, playback) {
            val snapshot = session.state.value
            if (playback != null && snapshot.endingRun() == playback) {
                val start = presentation.begin(snapshot, host?.title?.invoke())
                start?.let { VisibleEnding(snapshot.playback, it, presentation.motion) }
            } else {
                null
            }
        }
    if (run == null) {
        lastLines(session, window.readingHold, screen)
    } else {
        run.drive(session) { stage ->
            if (stage == EndingStage.HELD && host != null) host.arrived() else transition(stage)
        }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.toEdges().fillMaxSize().background(Color.Black))
            screenMotion(run.layer) {
                endingSurface(run.current, presentation.style, presentation.continueLabel, {
                    frozenScreen(screen)
                }) { run.finish(session.state.value, returnToTitle) }
            }
        }
    }
    // Own system Back until the title route replaces this ending. It comes now, so it stands before every Back of the page.
    // What lies over the phone has a Back of its own, and the last lines wait behind it.
    val covered = LocalGlass.current?.covered == true
    if ((window.readingHold && !covered) || run != null) BackHandler {}
}

/** Stop the retained screen's Back handlers and dwell observers before disabling pointer input. */
@Composable
private fun frozenScreen(screen: @Composable () -> Unit) {
    val preview = rememberLifecycleOwner(Lifecycle.State.CREATED)
    CompositionLocalProvider(LocalLifecycleOwner provides preview) {
        Box(Modifier.fillMaxSize().onPreviewKeyEvent { true }.clearAndSetSemantics { }) {
            screen()
            blockEndingTouches()
        }
    }
}

@Composable
private fun VisibleEnding.drive(
    session: TitleSession,
    transition: (EndingStage) -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val stage = current.stage
    val event by rememberUpdatedState(transition)
    LaunchedEffect(this, lifecycle, stage) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (session.state.value.endingRun() == playback) {
                announce(stage, event)
                playStage(session)
            }
        }
    }
}
