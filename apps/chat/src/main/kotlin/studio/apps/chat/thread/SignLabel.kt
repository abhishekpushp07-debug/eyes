package studio.apps.chat.thread

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import studio.apps.chat.ChatHost
import studio.apps.chat.LocalChatSkin
import studio.apps.chat.PlayedHost
import studio.apps.chat.Skin
import studio.apps.chat.composer.announcement
import studio.apps.chat.list.excerpt
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.timeline.DisplayClock
import studio.engine.query.Watch
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ThreadId
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext

private const val SPOKEN_DP = 1
private const val SINGLE = 1
private const val PAIR = 2
private const val NOTHING = 0

/** The empty rim beside the next icon. Two words may reach into it, so the header does not grow when the second comes. */
private const val RIM_DP = 20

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
            val now = playback?.run { signNow(session.state.value, thread, NO_SIGN) }
            ShownSign(word = now?.phase == SignPhase.STANDS)
        }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(shown, owner) {
        val frames = playback?.session?.state ?: return@LaunchedEffect
        val signs = frames.runningFold(NO_SIGN) { last, frame -> playback.signNow(frame, thread, last) }.drop(SINGLE)
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) { shown.follow(signs) }
    }
    return shown
}

private val NO_SIGN = SignNow(null, SignPhase.SHUT)

/** While a sign stands, the last message is the player's and the sign belongs to it. Two in a row have one each. */
private fun ChatPlayback.signNow(
    frame: SessionState,
    thread: ThreadId,
    last: SignNow,
): SignNow {
    if (!owns(frame)) return NO_SIGN
    if (Watch.sign(frame, thread) != null) {
        val rows = frame.view.items(OpContext.InThread(thread))
        return SignNow(rows.lastOrNull { it is Item.Bubble }?.seq, SignPhase.STANDS)
    }
    val stays = last.message?.let { Watch.stays(frame, thread, it) } == true
    return if (stays) last.copy(phase = SignPhase.PASSED) else NO_SIGN
}

/** A skin or a conversation that never says who is online has no second word either. */
@Composable
internal fun HeaderState.under(
    line: String,
    skin: Skin,
    words: HeaderWords,
): PresenceLine {
    val told = LocalSign.current?.word == true && skin.online && label.kind == ThreadKind.CHAT
    return presenceLine(line, words.online, words.again, online || typing, told)
}

/**
 * What is said without being asked for: nothing for most of the time, and null where a second word can never stand. It
 * keeps its words while it is said, even when she comes or goes meanwhile.
 */
@Composable
internal fun HeaderState.aloud(words: HeaderWords): String? {
    val sign =
        LocalSign.current?.takeIf { LocalChatSkin.current.online && label.kind == ThreadKind.CHAT } ?: return null
    val text = if (online || typing) words.again else words.online
    return remember(sign.voice) { if (sign.voice) text else "" }
}

/** The second word is never the part that is left out. [rim] says whether the space behind the text is free. */
@Composable
internal fun presenceText(
    line: PresenceLine,
    style: TextStyle,
    rim: Boolean,
) {
    if (line.short == null) return excerpt(line.shown, style)
    val measurer = rememberTextMeasurer(NOTHING)
    val spare = if (rim) with(LocalDensity.current) { RIM_DP.dp.roundToPx() } else NOTHING
    BoxWithConstraints {
        val room = constraints.maxWidth + spare
        val beside =
            remember(line, style, room, measurer) {
                line.beside(room) { measurer.measure(it, style, softWrap = false).size.width }
            }
        if (beside == null) {
            BasicText(line.shown, style = style, maxLines = PAIR)
        } else {
            BasicText(beside, Modifier.reaching(spare), style, maxLines = SINGLE)
        }
    }
}

/** Draw past the end by [spare] without taking the space from anybody. */
private fun Modifier.reaching(spare: Int): Modifier =
    layout { measurable, constraints ->
        val text = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + spare))
        layout(text.width.coerceAtMost(constraints.maxWidth), text.height) { text.placeRelative(NOTHING, NOTHING) }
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
