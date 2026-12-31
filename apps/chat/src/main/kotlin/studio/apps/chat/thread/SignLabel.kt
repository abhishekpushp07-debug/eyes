package studio.apps.chat.thread

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import studio.apps.chat.ChatHost
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.PlayedHost
import studio.apps.chat.Skin
import studio.apps.chat.composer.CHAT_TARGET_DP
import studio.apps.chat.composer.announcement
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.timeline.DisplayClock
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.ui.kit.Studio

private const val SPOKEN_DP = 1
private const val SINGLE = 1
private const val SECOND = 1
private const val NOTHING = 0

/** Where the name begins in the header, seen from the rows below it: behind the way back, the picture and their gap. */
private const val NAME_DP = 86

/** Read in the header only, so a frame of the story never composes the conversation again. */
internal val LocalSign = compositionLocalOf<ShownSign?> { null }

/** Is the word there, and is it being said? The two have their own times. */
internal class ShownSign(
    word: Boolean = false,
    voice: Boolean = false,
) {
    var word: Boolean by mutableStateOf(word)
        private set
    var voice: Boolean by mutableStateOf(voice)
        private set

    /** What its line takes from the history, in pixels. */
    var height: Int by mutableIntStateOf(NOTHING)

    suspend fun follow(signs: Flow<SignNow>) =
        coroutineScope {
            val now = signs.stateIn(this)
            launch { now.afterTheMessage(DisplayClock::monotonicMs).collect { word = it } }
            launch { now.afterTheAnswer(DisplayClock::monotonicMs).collect { voice = it } }
        }
}

@Composable
internal fun ChatHost.shownSign(thread: ThreadId): ShownSign = (this as? PlayedHost)?.playback.shownSign(thread)

@Composable
internal fun ChatPlayback?.shownSign(thread: ThreadId): ShownSign {
    val playback = this
    val shown =
        remember(playback, thread) {
            val now = playback?.run { signNow(session.state.value, thread, UNSEEN) }
            ShownSign(word = now?.sign?.phase == SignPhase.STANDS)
        }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(shown, owner) {
        val frames = playback?.session?.state ?: return@LaunchedEffect
        val seen = frames.runningFold(UNSEEN) { last, frame -> playback.signNow(frame, thread, last) }.drop(SINGLE)
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) { shown.follow(seen.map { it.sign }) }
    }
    return shown
}

private val NO_SIGN = SignNow(null, SignPhase.SHUT)

/** What the last frame said, and how far the conversation went in it. Null before the first frame. */
private data class SeenSign(
    val sign: SignNow,
    val upTo: Int? = null,
)

private val UNSEEN = SeenSign(NO_SIGN)

/**
 * While a sign stands, the last message is the player's and the sign belongs to it. Two in a row have one each. Her answer
 * can come in the same frame as his message: then the sign of that message has passed before anybody saw it stand.
 */
private fun ChatPlayback.signNow(
    frame: SessionState,
    thread: ThreadId,
    last: SeenSign,
): SeenSign {
    if (!owns(frame)) return UNSEEN
    val rows = frame.view.items(OpContext.InThread(thread))
    val upTo = rows.lastOrNull()?.seq ?: NOTHING
    if (Watch.sign(frame, thread) != null) {
        return SeenSign(SignNow(rows.lastOrNull { it is Item.Bubble }?.seq, SignPhase.STANDS), upTo)
    }
    val fresh =
        last.upTo?.let { known ->
            rows
                .asReversed()
                .asSequence()
                .map(Item::seq)
                .takeWhile { it > known }
        }
    val message = fresh?.firstOrNull { Watch.stays(frame, thread, it) } ?: last.sign.message
    val stays = message != null && Watch.stays(frame, thread, message)
    return SeenSign(if (stays) SignNow(message, SignPhase.PASSED) else NO_SIGN, upTo)
}

/** A skin or a conversation that never says who is online has no second word either. */
internal fun Skin.tellsOnline(kind: ThreadKind): Boolean = online && kind == ThreadKind.CHAT

@Composable
internal fun HeaderState.under(
    line: String,
    skin: Skin,
    words: HeaderWords,
): PresenceLine = presenceLine(line, words, LocalSign.current?.word == true && skin.tellsOnline(label.kind))

/**
 * What is said without being asked for: nothing for most of the time, and null where a second word can never stand. It
 * keeps its words while it is said, even when she comes or goes meanwhile.
 */
@Composable
internal fun HeaderState.aloud(words: HeaderWords): String? {
    val sign = LocalSign.current?.takeIf { LocalChatSkin.current.tellsOnline(label.kind) } ?: return null
    val text = if (online || typing) words.sign.both else words.sign.where
    return remember(sign.voice) { if (sign.voice) text else "" }
}

/**
 * The line of the sign right below the header, in the size and colour of the one above it. Its room comes from the top of
 * the [history] alone: the header, the newest message and the controls stay where they are, and so does every finger. The
 * heading speaks it.
 */
@Composable
internal fun belowTheHeader(
    line: String,
    kind: ThreadKind,
    history: @Composable () -> Unit,
) {
    val sign = LocalSign.current?.takeIf { LocalChatSkin.current.tellsOnline(kind) } ?: return history()
    val style = Studio.type.bodySmall.copy(color = Studio.colors.onSurfaceMedium)
    Layout({
        Box(propagateMinConstraints = true) { history() }
        if (sign.word) {
            Box(Modifier.background(Studio.colors.surface0).clearAndSetSemantics {}) { BasicText(line, style = style) }
        }
    }) { parts, room ->
        val word = parts.getOrNull(SECOND)?.measure(room.copy(minWidth = NOTHING, minHeight = NOTHING))
        // Where hardly a row would be left it lies over the first one.
        val taken = word?.height?.takeIf { room.maxHeight - it >= CHAT_TARGET_DP.dp.roundToPx() } ?: NOTHING
        sign.height = taken
        val rows = parts.first().measure(room.offset(vertical = -taken))
        layout(room.maxWidth, room.maxHeight) {
            rows.place(NOTHING, taken)
            word?.run { place(NAME_DP.dp.roundToPx().coerceIn(NOTHING, room.maxWidth - width), NOTHING) }
        }
    }
}

/** Polite, so it waits until her message has been read out. Nothing is said when the word goes. */
@Composable
internal fun signSpoken(
    voice: String?,
    content: @Composable () -> Unit,
) {
    if (voice == null) return content()
    Box {
        content()
        Box(Modifier.size(SPOKEN_DP.dp).announcement(voice))
    }
}
