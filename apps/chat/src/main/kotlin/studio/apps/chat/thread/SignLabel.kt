package studio.apps.chat.thread

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import studio.apps.chat.ChatHost
import studio.apps.chat.RouteHost
import studio.apps.chat.Skin
import studio.apps.chat.composer.announcement
import studio.apps.chat.list.excerpt
import studio.apps.chat.live.ChatPlayback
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
internal val LocalSign = compositionLocalOf<State<Boolean>?> { null }

@Composable
internal fun ChatHost.signed(thread: ThreadId): State<Boolean> {
    val playback = (this as? RouteHost)?.playback
    val signs =
        remember(playback, thread) {
            val frames = playback?.session?.state ?: return@remember flowOf(false)
            frames.map { playback.signedMessage(it, thread) }.afterTheMessage()
        }
    val now = remember(playback, thread) { playback?.run { signedMessage(session.state.value, thread) } != null }
    return signs.collectAsStateWithLifecycle(now)
}

/** While a sign stands, the last message is the player's and the sign belongs to it. Two in a row have one each. */
private fun ChatPlayback.signedMessage(
    frame: SessionState,
    thread: ThreadId,
): Int? {
    if (!owns(frame) || Watch.sign(frame, thread) == null) return null
    return frame.view
        .items(OpContext.InThread(thread))
        .lastOrNull { it is Item.Bubble }
        ?.seq
}

/** A skin or a conversation that never says who is online has no second word either. */
@Composable
internal fun HeaderState.under(
    line: String,
    skin: Skin,
    words: HeaderWords,
): PresenceLine {
    val told = LocalSign.current?.value == true && skin.online && label.kind == ThreadKind.CHAT
    return presenceLine(line, words.online, online || typing, told)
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

/** Polite, so it waits until the message itself has been read out. Nothing is said when the word goes. */
@Composable
internal fun signSpoken(
    line: PresenceLine,
    content: @Composable () -> Unit,
) {
    Box {
        content()
        Box(Modifier.size(SPOKEN_DP.dp).announcement(line.announced))
    }
}
