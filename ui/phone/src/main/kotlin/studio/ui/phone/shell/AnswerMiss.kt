package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

public val LocalAnswerMiss: ProvidableCompositionLocal<(SessionState) -> Unit> = staticCompositionLocalOf { {} }

/**
 * A window of its own lies over the hint of the shell, so there the player sees nothing of a miss. This says the same
 * line directly above [content]. The shell hears of the miss too, because it also counts them.
 */
@Composable
public fun missesHere(
    session: TitleSession,
    content: @Composable () -> Unit,
) {
    val shell = LocalAnswerMiss.current
    val here = remember(session) { AnswerMiss(session, null) }
    val both = remember(shell, here) { { frame: SessionState -> shell(frame).also { here.report(frame) } } }
    CompositionLocalProvider(LocalAnswerMiss provides both) {
        Column {
            here.hintLine()
            content()
        }
    }
}

/** One visible hint per playback. A new miss restarts the timer, even if its line is identical. */
@Stable
internal class AnswerMiss(
    private val owner: TitleSession,
    private val choices: ToolChoices?,
) {
    private val playback = owner.state.value.playback
    private var pending by mutableStateOf<Hint?>(null)

    private class Hint(
        val index: Int,
        val line: String?,
    )

    internal fun report(frame: SessionState) {
        if (owner.state.value !== frame || frame.playback != playback || frame.decisionContext == null) return
        val prompt = frame.interaction ?: return
        choices?.missed(frame)
        pending = Hint(prompt.index, frame.toolMissLine)
    }

    @Composable
    fun Provide(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalAnswerMiss provides ::report) {
            Column(Modifier.fillMaxSize()) {
                hintLine()
                Box(Modifier.fillMaxSize()) { content() }
            }
        }
    }

    /** Reserve space while the message is live so the player can still read the question. */
    @Composable
    internal fun hintLine() {
        val hint = pending ?: return
        val frame by owner.state.collectAsState()
        val current =
            frame.playback == playback && frame.interaction?.index == hint.index &&
                frame.decisionContext != null
        LaunchedEffect(hint, current) {
            if (current) delay(HINT_MS)
            if (pending === hint) pending = null
        }
        if (current) {
            Text(
                hint.line ?: Studio.lexicon.text(LexKeys.TOOL_MISS_DEFAULT),
                Modifier
                    .fillMaxWidth()
                    .background(Studio.colors.surface2)
                    .padding(horizontal = Studio.dimens.space16, vertical = Studio.dimens.space8)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                style = Studio.type.label,
                maxLines = HINT_LINES,
            )
        }
    }

    private companion object {
        const val HINT_LINES = 2
        const val HINT_MS = 2_000L
    }
}
