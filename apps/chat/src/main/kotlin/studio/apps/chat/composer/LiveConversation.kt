package studio.apps.chat.composer

import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.live.idleHints
import studio.apps.chat.live.nudgeGlow
import studio.apps.chat.live.rememberChatCues
import studio.apps.chat.live.resetIdleOnTouch
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.rememberChatMedia
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.model.PacingProfile
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.GhostKeys
import kotlin.math.roundToLong

private const val NO_DURATION = 0L
private const val NORMAL = 1f
private const val SPACE = "Space"
private const val ARCHIVE = "You can’t reply to this conversation"

/** The route owns both the controls and the row layer. Disposing either retires all retained presses. */
@Composable
internal fun liveConversation(
    host: AppPluginHost,
    thread: ThreadId,
    modifier: Modifier = Modifier,
    scrollToBottom: () -> Unit = {},
    timeline: @Composable () -> Unit,
) {
    val playback = host.chatPlayback()
    if (playback == null) {
        timeline()
        return
    }
    val controls = rememberSessionControls(playback)
    val frame = playback.session.state.collectAsState()
    val actions =
        remember(host, controls, thread) {
            LiveSending(playback, thread, controls, host.services as ChatServices) { host.chatPlayback() === playback }
        }
    val bounds = remember(actions) { FlightBounds(actions) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    DisposableEffect(actions) { onDispose { actions.retire() } }
    val watch =
        modifier.fillMaxSize().onSizeChanged {
            if (size != IntSize.Zero && size != it) actions.retire()
            size = it
        }
    val media = rememberChatMedia(host, thread, size)
    CompositionLocalProvider(LocalFlight provides bounds, media) {
        mediaTheme(words = host.lex) {
            Box(watch.resetIdleOnTouch(actions.service.idle)) {
                val body = Modifier.fillMaxSize().conversationBodyTap(frame, controls, thread)
                mountedArea(host, frame, actions, scrollToBottom) {
                    Box(body) { timeline() }
                }
                liveFlight(bounds)
            }
        }
    }
}

@Composable
private fun mountedArea(
    host: AppPluginHost,
    frame: State<SessionState>,
    sender: LiveSending,
    scroll: () -> Unit,
    timeline: @Composable () -> Unit,
) {
    val request = remember(host, sender) { host.requestFor(sender) }
    val state = frame.value
    val projected =
        remember(sender, state.view, state.director.mode, state.director.focus, state.director.locked) {
            sender.project(state, request)
        }
    val current = if (sender.busy) request else projected.request
    holdChosenLine(sender, flightDuration(host, state), scroll)
    val bottom = rememberUpdatedState(current)
    val proof = rememberLiveProof(host, rememberUpdatedState(sender), bottom, scroll)
    if (proof != null) {
        proof.Conversation(host, sender.service.nudgesEnabled, frame, bottom, timeline)
        return
    }
    val rows: @Composable () -> Unit = {
        mountedTimeline(current.readOnly, host, sender, frame, timeline)
    }
    bottomArea(current, Studio.reduceMotion, timeline = rows) { kind ->
        if (state.director.mode == DirectorMode.IDLE) {
            val ready = state.director.ready?.context == OpContext.InThread(sender.thread)
            idleHints(sender, state.committedInputs.toLong(), ready, kind)
        }
        val style = studioComposerStyle()
        val token = sender.drawn()
        when (kind) {
            BottomKind.COMPOSER -> {
                liveComposer(host, sender, state, token, scroll)
            }

            BottomKind.OPTIONS -> {
                projected.tray?.let { liveReplies(host, sender, token, it) }
            }

            BottomKind.TOOL, BottomKind.PROOF -> {
                Box(Modifier.nudgeGlow(sender.service.idle, style.accent)) { pendingStrip(host, state, sender) }
            }

            BottomKind.READ_ONLY -> {
                storyStrip(ARCHIVE, style.text)
            }

            BottomKind.ACTIONS -> {}
        }
    }
}

@Composable
private fun liveReplies(
    host: AppPluginHost,
    sender: LiveSending,
    token: InputToken,
    tray: OptionTray,
) {
    val style = studioComposerStyle()
    val cues = rememberChatCues(host)
    Box(Modifier.nudgeGlow(sender.service.idle, style.accent)) {
        replyChips(tray.options, style, host.lex) {
            if (sender.pick(token, tray, it)) cues.request(ChatEvent.CHOOSE)
        }
    }
}

@Composable
private fun holdChosenLine(
    sender: LiveSending,
    duration: Long,
    scroll: () -> Unit,
) {
    val held = sender.chosen ?: return
    LaunchedEffect(held) {
        delay((HOLD_MS - (SystemClock.uptimeMillis() - held.chosenAtMs)).coerceAtLeast(NO_DURATION))
        sender.flyReply(held, duration)
        scroll()
    }
}

@Composable
private fun pendingStrip(
    host: AppPluginHost,
    state: SessionState,
    sender: LiveSending,
) {
    val interaction = state.interaction ?: return
    val kind = interaction.tool ?: interaction.present.name.lowercase()
    storyStrip(interaction.prompt, studioComposerStyle().text) {
        if (sender.visible() && sender.playback.session.state.value.view === state.view) {
            host.nav.showSurface(SurfaceRequest(kind, interaction))
        }
    }
}

@Composable
private fun liveComposer(
    host: AppPluginHost,
    sender: LiveSending,
    owner: SessionState,
    token: InputToken,
    scroll: () -> Unit,
) {
    val selector = rememberDirectorComposer(sender.playback, sender.thread, host.lex)
    val style = studioComposerStyle()
    val reduced = Studio.reduceMotion
    val press = Studio.motion.press.fromScale
    val cue = rememberSendCue(host)
    val visible = remember(selector, sender) { derivedStateOf { sender.field(selector.field.value) } }
    val duration = flightDuration(host, owner)
    val actions =
        remember(
            sender,
            token,
            cue,
            duration,
            reduced,
            scroll,
            owner.director.ready,
            owner.director.composing != null,
        ) {
            ComposerActions(
                { sender.send(token, owner, duration, cue, scroll) },
                reduced,
                pressed = { if (sender.pressed()) press else sender.service.idle.scale },
                travelling = { sender.path != null },
            )
        }
    Column {
        composer(visible, host.lex, style, actions)
        if (visible.value is ComposerState.Ghost) {
            val keys = GhostKeys(SPACE, style.input, style.accent, style.text.color, reduced)
            draftKeyboard(keys, selector.keyboard)
        }
        if ((host.services as? ChatServices)?.autoSend == true && visible.value is ComposerState.Ready &&
            !sender.busy
        ) {
            val profile = host.title.manifest.pacing
            progress(profile.paced(profile.maxReadMs, owner.director.pace), style)
        }
    }
}

@Composable
private fun rememberSendCue(host: AppPluginHost): () -> Unit {
    val cues = rememberChatCues(host)
    return remember(cues) { { cues.request(ChatEvent.SEND) } }
}

@Composable
private fun flightDuration(
    host: AppPluginHost,
    state: SessionState,
): Long {
    if (Studio.reduceMotion) return NO_DURATION
    val time =
        Studio.motion.sendFly.durationMs
            ?.toLong() ?: SEND_FLY_MS
    return host.title.manifest.pacing
        .paced(time, state.director.pace)
}

private fun PacingProfile.paced(
    time: Long,
    pace: Pace,
): Long =
    when (pace) {
        Pace.NORMAL -> time
        Pace.FAST -> (time * fastMultiplier).roundToLong()
        Pace.INSTANT -> NO_DURATION
    }

/** This is a draw clock only. The director is the only owner of the auto-send deadline. */
@Composable
private fun progress(
    duration: Long,
    style: ComposerStyle,
) {
    val timer = remember(duration) { AutoSend {}.apply { ready(SystemClock.uptimeMillis(), duration, true) } }
    val time = remember(timer) { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(timer) {
        while (timer.progress(time.longValue) < NORMAL) {
            withFrameNanos { time.longValue = SystemClock.uptimeMillis() }
        }
    }
    autoSendProgress(timer, style.accent) { time.longValue }
}

@Composable
private fun mountedTimeline(
    archived: Boolean,
    host: AppPluginHost,
    sender: LiveSending,
    frame: State<SessionState>,
    timeline: @Composable () -> Unit,
) {
    if (archived) {
        CompositionLocalProvider(LocalArchivedConversation provides true, content = timeline)
    } else {
        quoteTimeline(host, sender, frame, timeline)
    }
}

private fun AppPluginHost.requestFor(sender: LiveSending): BottomRequest {
    val entry = title.cast.threads.firstOrNull { it.id == sender.thread }
    return BottomRequest(sender.thread, readOnly = entry?.kind == ThreadKind.ARCHIVE)
}
