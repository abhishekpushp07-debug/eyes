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
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.Text

public val LocalAnswerMiss: ProvidableCompositionLocal<(SessionState) -> Unit> = staticCompositionLocalOf { {} }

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
        val tool: String?,
        val line: String?,
    ) {
        /** The author's own line, then the word of this tool, and only then the one that serves them all. */
        fun text(words: Lexicon): String =
            line ?: words.snapshot()[TOOL_MISS + tool] ?: words.text(LexKeys.TOOL_MISS_DEFAULT)
    }

    private fun report(frame: SessionState) {
        if (owner.state.value !== frame || frame.playback != playback || frame.decisionContext == null) return
        val prompt = frame.interaction ?: return
        choices?.missed(frame)
        pending = Hint(prompt.index, prompt.tool, frame.toolMissLine)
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
    private fun hintLine() {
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
            val words = Studio.lexicon
            Text(
                remember(hint, words) { hint.text(words) },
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
        const val TOOL_MISS = "tool.miss."
        const val HINT_LINES = 2
        const val HINT_MS = 2_000L
    }
}
