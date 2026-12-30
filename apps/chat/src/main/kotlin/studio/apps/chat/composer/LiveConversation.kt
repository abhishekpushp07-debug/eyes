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
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import studio.apps.chat.ChatServices
import studio.apps.chat.chatPlayback
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.live.nudgeGlow
import studio.apps.chat.live.rememberChatCues
import studio.apps.chat.live.resetIdleOnTouch
import studio.apps.chat.media.LocalViewerCoverage
import studio.apps.chat.media.ViewerCoverage
import studio.apps.chat.media.mediaTheme
import studio.apps.chat.media.openedFilm
import studio.apps.chat.media.rememberChatMedia
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.query.Cases
import studio.engine.session.SessionState
import studio.kernel.ThreadId
import studio.script.model.PacingProfile
import studio.ui.kit.Studio
import studio.ui.phone.envelope.SealingEnvelope
import studio.ui.phone.envelope.WaitingEnvelope
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalToolAside
import kotlin.math.roundToLong

private const val NO_DURATION = 0L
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
    val playback = host.chatPlayback() ?: return timeline()
    val controls = rememberSessionControls(playback)
    val frame = playback.session.state.collectAsState()
    val viewer = LocalViewerCoverage.current ?: remember(host, thread) { ViewerCoverage() }
    val actions =
        remember(host, controls, thread, viewer) {
            LiveSending(playback, thread, controls, host.services as ChatServices) {
                !viewer.open && host.chatPlayback() === playback
            }
        }
    val paused = remember(frame) { derivedStateOf { frame.value.director.mode == DirectorMode.PAUSED } }
    val bounds = remember(actions, paused) { FlightBounds(actions, paused) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    DisposableEffect(actions) { onDispose { actions.retire() } }
    val watch =
        modifier.fillMaxSize().onSizeChanged {
            if (size != IntSize.Zero && size != it) actions.retire()
            size = it
        }
    val media = rememberChatMedia(host, thread, size)
    val words = remember(host) { SpeakerWords(host.title.cast, host.lex) }
    CompositionLocalProvider(
        LocalFlight provides bounds,
        LocalViewerCoverage provides viewer,
        LocalSpeakerWords provides words,
        media,
    ) {
        mediaTheme(words = host.lex) {
            Box(watch.resetIdleOnTouch(actions.service.idle)) {
                val body = Modifier.fillMaxSize().conversationBodyTap(frame, controls, thread)
                mountedArea(host, frame, actions, scrollToBottom) {
                    Box(body) { timeline() }
                }
                liveFlight(bounds)
                SealingEnvelope(playback.session)
                openedFilm(host)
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
    val request = remember(host, sender) { host.requestFor(sender.thread) }
    val state = frame.value
    val projected =
        remember(sender, state.view, state.director.mode, state.director.focus, state.director.locked) {
            sender.project(state, request)
        }
    val current = if (sender.busy) request else projected.request
    holdChosenLine(sender, flightDuration(host, state), scroll)
    val bottom = rememberUpdatedState(current)
    val proof = rememberLiveProof(host, rememberUpdatedState(sender), bottom, scroll)
    // The picker changes the timeline's parent, but the unread position belongs to the whole visit.
    val latest = rememberUpdatedState(timeline)
    val conversation = remember(sender) { movableContentOf { latest.value() } }
    if (proof != null) return proof.Conversation(host, sender.service.nudgesEnabled, frame, bottom, conversation)
    val rows: @Composable () -> Unit = { mountedTimeline(current.readOnly, host, sender, frame, conversation) }
    sender.liveBottomArea(current, frame, rows) { kind ->
        val style = studioComposerStyle()
        val token = sender.drawn()
        when (kind) {
            BottomKind.COMPOSER -> {
                liveComposer(host, sender, state, token, scroll)
            }

            BottomKind.OPTIONS -> {
                projected.tray?.let { tray ->
                    timedReplies(sender.playback.session, state, style) { liveReplies(host, sender, token, tray) }
                }
            }

            BottomKind.TOOL, BottomKind.PROOF -> {
                Box(Modifier.nudgeGlow(sender.service.idle, style.accent)) {
                    channelComposer(host, state, sender) { pendingStrip(host, state, sender) }
                }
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
    val interaction = state.interaction?.takeUnless { LocalToolAside.current } ?: return
    val kind = interaction.tool ?: interaction.present.name.lowercase()
    val open = { if (sender.canOpen(state)) host.nav.showSurface(SurfaceRequest(kind, interaction)) }
    if (kind == Cases.ENVELOPE) return WaitingEnvelope(sender.playback.session, state, open)
    storyStrip(interaction.prompt, studioComposerStyle().text, open)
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
    val sent = remember(owner, sender) { owner.sentTo(sender.thread) }
    val visible = remember(selector, sender, sent) { derivedStateOf { sender.field(sent ?: selector.field.value) } }
    val ready = remember(visible) { derivedStateOf { visible.value is ComposerState.Ready } }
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
    if (sent != null) sendsItself(actions)
    Column {
        if (!sender.busy && owner.showsDeferredProof(sender.thread)) pendingStrip(host, owner, sender)
        composer(visible, host.lex, style, actions)
        composerKeyboard(host.title.manifest.phone, visible, selector.keyboard, style, reduced)
        if (sent == null && ready.value && !sender.busy) {
            sendProgress(host, owner)?.let { autoSendProgress(it, style.accent) }
        }
    }
}

private fun sendProgress(
    host: AppPluginHost,
    owner: SessionState,
): SendProgress? {
    val remaining = owner.director.ready?.autoSendRemainingMs ?: return null
    val profile = host.title.manifest.pacing
    val total = profile.paced(profile.maxReadMs, owner.director.pace)
    val paused = owner.director.mode == DirectorMode.PAUSED
    return SendProgress(owner.committedInputs, total, remaining, paused)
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
