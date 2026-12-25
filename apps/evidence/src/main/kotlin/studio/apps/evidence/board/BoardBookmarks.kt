package studio.apps.evidence.board

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import studio.apps.evidence.detail.DetailActions
import studio.apps.evidence.detail.PinDetail
import studio.apps.evidence.detail.PinDetailView
import studio.apps.evidence.picker.EvidenceRecents
import studio.engine.query.NotebookPage
import studio.engine.query.NotebookReader
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.TitleSession.SavedLine
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.TitleManifest
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.VisibleInfo

/** One playback. Signed pages and revealed file lines never enter the proof picker. */
@Stable
public class EvidenceBookmarks(
    private val owner: TitleSession,
    manifest: TitleManifest,
    private val describe: ((Lexicon, VisibleInfo, InfoTarget) -> Pair<String, String>?)? = null,
    reading: EvidenceReading? = null,
    group: (@Composable (VisibleInfo, String?) -> Unit)? = null,
) {
    internal val groups = group?.let { GroupSources(owner, it) }
    private val reader = NotebookReader(owner, manifest)
    internal val papers = reading?.let { ReadingSources(owner, reader, it) }

    internal fun boards(
        visible: Flow<BoardState>,
        words: Lexicon,
        recent: EvidenceRecents?,
    ): Flow<BoardState> {
        val additions =
            owner.state
                .map { state -> bookmarks(state, words) }
                .onStart { emit(emptyList()) }
                .distinctUntilChanged()
        return visible.combine(additions) { board, saved ->
            if (saved.isEmpty()) board else orderedBoard(board.newest.asReversed() + saved, recent)
        }
    }

    private suspend fun bookmarks(
        frame: SessionState,
        words: Lexicon,
    ): List<HeldPin> {
        val pages = reader.bookmarks(frame).asReversed().mapNotNull { it.bookmark(words) }
        if (frame.viewState.linePins.isEmpty() && frame.viewState.infoPins.isEmpty()) return pages
        val episode = frame.episode.episode.toString()
        val lines =
            if (frame.viewState.linePins.isEmpty()) {
                emptyList()
            } else {
                owner.savedLines(frame).map { it.bookmark(words, episode) }
            }
        val groups =
            owner.savedInfo(frame).mapNotNull { (target, visible) ->
                val entry = describe?.invoke(words, visible, target) ?: return@mapNotNull null
                val origin = PinSource(target.key, words.text(LexKeys.CHAT_INFO), null, episode)
                HeldPin(target.key, entry.first, entry.second, origin, true)
            }
        return pages + lines + groups
    }

    internal suspend fun remove(pin: HeldPin): Boolean {
        if (!pin.isReadOnlyBookmark) return false
        val frame = owner.state.value
        if (pin.key.startsWith(INFO_KEY)) {
            val row = owner.savedInfo(frame).singleOrNull { it.first.key == pin.key } ?: return false
            return owner.setInfoPin(frame, row.first, false)
        }
        if (pin.key.startsWith(LINE_KEY)) {
            val line = owner.savedLines(frame).singleOrNull { it.key == pin.key } ?: return false
            return line.excerpt == pin.description && owner.setLinePin(frame, line.line, false)
        }
        val page = reader.bookmarks(frame).singleOrNull { it.key == pin.key } ?: return false
        return page.text == pin.description && reader.setBookmark(frame, page, false)
    }
}

private const val PAGE_KEY = "notebook:"
private const val LINE_KEY = "document:"
private const val INFO_KEY = "group:"

internal val InfoTarget.key: String get() = "$INFO_KEY${thread.value}:$row"

internal val NotebookPage.key: String get() = "$PAGE_KEY${episode.season.value}:${episode.episode}:$number"

internal val SavedLine.key: String get() = "$LINE_KEY${line.file.value}:${line.number}"

internal val HeldPin.isDocument: Boolean get() = key.startsWith(LINE_KEY)

internal val HeldPin.isReadOnlyBookmark: Boolean
    get() =
        player && source.thread == null &&
            (key.startsWith(PAGE_KEY) || isDocument || key.startsWith(INFO_KEY))

private fun NotebookPage.bookmark(words: Lexicon): HeldPin? {
    if (written == null) return null
    val origin = PinSource(key, words.text(LexKeys.NOTEBOOK_PAGES), null, episode.episode.toString())
    return HeldPin(key, date.format(), text, origin, true)
}

private fun SavedLine.bookmark(
    words: Lexicon,
    episode: String,
): HeldPin {
    val origin = PinSource(key, words.text(LexKeys.FILES_TITLE), null, episode)
    return HeldPin(key, "$label · ${line.number}", excerpt, origin, true)
}

@Composable
internal fun BookmarkDetail(
    pin: HeldPin,
    bookmarks: EvidenceBookmarks,
    active: () -> Boolean,
    back: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var removing by remember(pin.key) { mutableStateOf(false) }
    val actions =
        DetailActions(
            back = back,
            active = active,
            remove = {
                if (!removing && active()) {
                    removing = true
                    scope.launch {
                        if (active() && bookmarks.remove(pin) && active()) back()
                        removing = false
                    }
                }
            },
        )
    val detail: @Composable (((PinSource) -> Unit)?) -> Unit = { source ->
        PinDetailView(PinDetail(pin, "", emptyList(), null), actions.copy(showSource = source))
    }
    val papers = bookmarks.papers
    if (papers != null && (pin.isDocument || pin.key.startsWith(PAGE_KEY))) {
        papers.Detail(pin, detail)
    } else {
        GroupOrigin(pin, bookmarks, detail)
    }
}
