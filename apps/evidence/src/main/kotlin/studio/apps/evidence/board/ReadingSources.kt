package studio.apps.evidence.board

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import studio.engine.query.NotebookPage
import studio.engine.query.NotebookReader
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.TitleSession.SavedLine
import studio.script.model.LexKeys
import studio.ui.kit.Studio
import studio.ui.kit.components.QuietButton
import studio.ui.phone.plugin.evidenceViewer
import studio.ui.phone.shell.PageBackHandler

/** Render the actual file and notebook in their own modules, with no cross-app write callbacks. */
public class EvidenceReading(
    internal val document: @Composable (SavedLine) -> Unit,
    internal val notebook: @Composable (NotebookPage) -> Unit,
)

@Stable
internal class ReadingSources(
    private val owner: TitleSession,
    private val reader: NotebookReader,
    private val render: EvidenceReading,
) {
    private val playback = owner.state.value.playback

    private fun readable(frame: SessionState): Boolean =
        frame.playback == playback && frame.status == SessionStatus.PLAYING &&
            !frame.director.locked && frame.director.gate == null

    private suspend fun resolve(
        frame: SessionState,
        pin: HeldPin,
    ): (@Composable () -> Unit)? {
        if (!readable(frame)) return null
        if (pin.isDocument) return document(frame, pin)
        val page = reader.bookmarks(frame).singleOrNull { it.key == pin.key } ?: return null
        if (page.written == null || page.text != pin.description) return null
        return { render.notebook(page) }
    }

    private fun document(
        frame: SessionState,
        pin: HeldPin,
    ): (@Composable () -> Unit)? {
        val saved = owner.savedLines(frame).singleOrNull { it.key == pin.key } ?: return null
        if (saved.excerpt != pin.description) return null
        return { render.document(saved) }
    }

    @Composable
    fun Detail(
        pin: HeldPin,
        content: DetailContent,
    ) {
        val frame = owner.state.collectAsState().value
        // The story goes on behind the page he reads. The page stays until the new moment has none for him.
        var source by remember(pin) { mutableStateOf<(@Composable () -> Unit)?>(null) }
        var opened by remember(pin) { mutableStateOf(false) }
        LaunchedEffect(frame, pin) {
            val ready = resolve(frame, pin)
            if (owner.state.value === frame) source = ready
        }
        val page = source.takeIf { readable(frame) } ?: return content(null) { true }
        if (!opened) {
            val open: (PinSource) -> Unit = { if (owner.state.value === frame) opened = true }
            content(open) { !opened }
            return
        }
        val close = { opened = false }
        evidenceViewer()
        PageBackHandler(close)
        Column(Modifier.fillMaxSize()) {
            QuietButton(Studio.lexicon.text(LexKeys.CHAT_BACK), close)
            if (owner.state.value === frame) page()
        }
    }
}
