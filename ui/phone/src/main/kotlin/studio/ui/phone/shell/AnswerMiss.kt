package studio.ui.phone.shell

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.words.P52Words
import studio.script.model.words.P68Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import kotlin.math.roundToInt

public val LocalAnswerMiss: ProvidableCompositionLocal<(SessionState) -> Unit> = staticCompositionLocalOf { {} }

/**
 * For a wrong answer that he gives a second time. The story has said something about it already, so the author's line for
 * a thing nobody asks about would be a lie. Null outside of a phone: then it is a miss like any other.
 */
public val LocalAnswerAgain: ProvidableCompositionLocal<((SessionState) -> Unit)?> = staticCompositionLocalOf { null }

/**
 * A window of its own lies over the hint of the shell, so there the player sees nothing of a miss. This says the same
 * line beside his finger in that window. The shell hears of the miss too, because it also counts them.
 */
@Composable
public fun missesHere(
    session: TitleSession,
    content: @Composable () -> Unit,
) {
    val shell = LocalAnswerMiss.current
    val here = remember(session) { AnswerMiss(session, null) }
    here.Provide(shell, content)
}

/** One visible hint per playback. It lies just above the finger that asked and stays until he presses again. */
@Stable
internal class AnswerMiss(
    private val owner: TitleSession,
    private val choices: ToolChoices?,
) {
    private val playback = owner.state.value.playback
    private var pending by mutableStateOf<Hint?>(null)

    /** Null when the answer came from a key or from a screen reader. Then the line gets room of its own at the top. */
    private var pressedAt: Float? = null
    private var pressedMs = NEVER

    private class Hint(
        val index: Int,
        val tool: String?,
        val line: String?,
        val at: Float?,
        /** No miss at all: what else there is to say of his answer. */
        val other: String? = null,
    ) {
        /** The author's own line, then the word of this tool, and only then the one that serves them all. */
        fun text(words: Lexicon): String =
            other?.let { words.text(it) } ?: line ?: words.snapshot()[TOOL_MISS + tool]
                ?: words.text(LexKeys.TOOL_MISS_DEFAULT)
    }

    /** His answer came too late: the story asks something else. */
    internal fun movedOn() {
        val now =
            owner.state.value.interaction
                ?.index ?: return
        pending = Hint(now, null, null, pressedAt, P52Words.ASKS_ELSE)
    }

    private fun report(
        frame: SessionState,
        other: String? = null,
    ) {
        if (owner.state.value !== frame || frame.playback != playback || frame.decisionContext == null) return
        val prompt = frame.interaction ?: return
        choices?.missed(frame)
        val justNow = SystemClock.uptimeMillis() - pressedMs < JUST_MS
        pending = Hint(prompt.index, prompt.tool, frame.toolMissLine, pressedAt.takeIf { justNow }, other)
    }

    @Composable
    fun Provide(
        also: (SessionState) -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        val told = remember(also) { { frame: SessionState -> also(frame).also { report(frame) } } }
        val again = remember(also) { { frame: SessionState -> also(frame).also { report(frame, P68Words.ANSWERED) } } }
        CompositionLocalProvider(LocalAnswerMiss provides told, LocalAnswerAgain provides again) {
            val hint = shown()
            Box(Modifier.fillMaxSize().then(presses)) {
                Column {
                    if (hint != null && hint.at == null) line(hint, Modifier.fillMaxWidth())
                    Box(Modifier.fillMaxSize()) { content() }
                }
                if (hint?.at != null) line(hint, Modifier.beside(hint.at))
            }
        }
    }

    /** Looks on and takes nothing from what lies under the finger. */
    private val presses =
        Modifier.pointerInput(this) {
            awaitPointerEventScope {
                while (true) {
                    // The finger that comes or goes is the one that answers. A thumb that only rests is not.
                    val changes = awaitPointerEvent(PointerEventPass.Initial).changes
                    val finger = changes.lastOrNull { it.pressed != it.previousPressed } ?: continue
                    pressedAt = finger.position.y
                    pressedMs = SystemClock.uptimeMillis()
                    if (finger.pressed) pending = null
                }
            }
        }

    @Composable
    private fun shown(): Hint? {
        val hint = pending ?: return null
        val frame by owner.state.collectAsState()
        val current =
            frame.playback == playback && frame.interaction?.index == hint.index &&
                frame.decisionContext != null
        LaunchedEffect(hint, current) { if (!current && pending === hint) pending = null }
        return hint.takeIf { current }
    }

    @Composable
    private fun line(
        hint: Hint,
        place: Modifier,
    ) {
        val dimens = Studio.dimens
        val words = Studio.lexicon
        // A second miss with the same words is a new line, or nobody would hear it.
        key(hint) {
            Text(
                remember(hint, words) { hint.text(words) },
                place
                    .padding(horizontal = dimens.space16)
                    .clip(RoundedCornerShape(dimens.space12))
                    .background(Studio.colors.surface2)
                    .padding(horizontal = dimens.space16, vertical = dimens.space12)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                style = Studio.type.label,
            )
        }
    }

    private companion object {
        const val TOOL_MISS = "tool.miss."
        const val JUST_MS = 1_000L
    }
}

/** Above the finger, or below it where there is no room above. */
private fun Modifier.beside(finger: Float): Modifier =
    layout { measurable, limits ->
        val line = measurable.measure(limits.copy(minWidth = NONE, minHeight = NONE))
        val room = limits.maxHeight - line.height
        val clear = CLEAR.dp.roundToPx()
        val above = finger.roundToInt() - clear - line.height
        val top = if (above >= clear) above else finger.roundToInt() + clear
        layout(limits.maxWidth, limits.maxHeight) {
            line.place((limits.maxWidth - line.width) / HALVES, top.coerceIn(NONE, room))
        }
    }

private const val NONE = 0
private const val HALVES = 2
private const val NEVER = 0L

/** Past the edge of a thumb. */
private const val CLEAR = 36
