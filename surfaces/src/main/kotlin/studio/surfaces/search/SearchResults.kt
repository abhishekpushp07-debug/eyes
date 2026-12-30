package studio.surfaces.search

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import studio.engine.director.DirectorMode
import studio.engine.edit.worded
import studio.engine.phone.Phones
import studio.engine.query.selectors
import studio.engine.search.MessageMatch
import studio.engine.search.PhoneSearch
import studio.engine.session.HistoryItem
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import java.lang.ref.WeakReference
import java.util.Collections

internal enum class SearchKind(
    val label: String,
) {
    MESSAGE(LexKeys.SEARCH_MESSAGE),
    MEDIA(LexKeys.SEARCH_MEDIA),
    DOCUMENT(LexKeys.CHAT_DOCUMENT),
}

@Immutable
internal data class SearchScope(
    val thread: ThreadId? = null,
    val kind: SearchKind? = null,
    val from: StoryInstant? = null,
    val to: StoryInstant? = null,
) {
    fun permits(
        id: ThreadId,
        item: Item.Bubble,
    ): Boolean {
        if (thread != null && id != thread) return false
        if (kind != null && kind != item.body.searchKind()) return false
        val at = item.at ?: return from == null && to == null
        return (from == null || from <= at) && (to == null || at <= to)
    }
}

/** Only an acknowledged transcript can replace the visible caption. Archive rows need a separate file grant. */
internal class SearchAddress(
    val thread: ThreadId,
    val seq: Long,
    positions: Collection<Int>,
    val kind: SearchKind = SearchKind.MESSAGE,
    private val match: MessageMatch? = null,
) {
    val earlier: HistoryItem? get() = match?.earlier

    fun text(item: Item.Bubble): String = match?.transcript ?: item.body.displayText()

    val key: String get() = thread.value + "/" + (earlier?.episode ?: "live") + "/" + seq
    val positions: Set<Int> = Collections.unmodifiableSet(positions.toSet())
}

internal class FoundRow(
    val address: SearchAddress,
    val conversation: String,
    item: Item.Bubble,
    archive: SessionState? = null,
) {
    private val original = WeakReference(item)
    private val granted = archive?.let { WeakReference(it) }

    fun current(state: SessionState): Item.Bubble? {
        if (granted != null && granted.get() !== state) return null
        return state.bubble(address)?.takeIf { it === original.get() }
    }
}

/** The row that brought the phone in hand. Null for a title that is one phone. */
internal val SessionState.hand: Int? get() = Phones.inHand(this)?.since

/** UI-thread owner. Close on save replacement, even if the actor is being reused. */
@Stable
internal class SearchResults(
    val session: TitleSession,
    private val navigation: SearchSurface<ThreadId>,
    private val anonymous: Set<ThreadId> = emptySet(),
) : AutoCloseable {
    private val playback = session.state.value.playback
    private val hand = session.state.value.hand
    private val queries = SearchState<SearchScope, FoundRow>(RECENT_LIMIT)
    private var closed by mutableStateOf(false)
    private var response by mutableStateOf<SearchRequest<SearchScope>?>(null)
    private var published by mutableStateOf<List<FoundRow>>(emptyList())
    private var searches by mutableStateOf<List<String>>(emptyList())
    val rows: List<FoundRow> get() = if (visible(session.state.value)) published else emptyList()

    /** What lies on the page, also while he is away for a moment. Only [rows] answer to him. */
    val lying: List<FoundRow> get() = if (lies(session.state.value)) published else emptyList()
    val recent: List<String> get() = if (visible(session.state.value)) searches else emptyList()
    var reading by mutableStateOf<FoundRow?>(null)
        private set
    var minimized by mutableStateOf(false)
        private set
    var emptyResponse by mutableStateOf(false)
        private set

    val frames get() = session.state

    /** The page lies open on this phone. While he is away it stays there, or a question on it would be gone when he returns. */
    fun lies(frame: SessionState): Boolean =
        !closed && frame.playback == playback && frame.hand == hand && frame.status == SessionStatus.PLAYING &&
            !frame.director.locked && frame.director.gate == null

    fun visible(frame: SessionState): Boolean = lies(frame) && frame.director.mode != DirectorMode.PAUSED

    fun change(
        text: String,
        scope: SearchScope,
        nowMs: Long,
    ) {
        if (!visible(session.state.value)) return
        val timeOnly = scope.from != null || scope.to != null
        // The same words in the next frame of the story are the same search. Its button does not go away under his finger.
        response = response?.takeIf { it.filters == scope && it.text == text }
        queries.change(text, scope, nowMs, timeOnly)
        published = queries.results
        if (text.isBlank() && !timeOnly) emptyResponse = false
    }

    /** Retain the previous page during debounce. Never project a result from another publication. */
    suspend fun refresh(
        nowMs: Long,
        lookup: suspend (SearchRequest<SearchScope>) -> List<SearchAddress>,
    ): Boolean {
        val frame = session.state.value
        if (!visible(frame)) return false
        val request = queries.takeDue(nowMs) ?: return false
        val matches = lookup(request)
        currentCoroutineContext().ensureActive()
        val conversations = session.selectors.threadRows.first()
        val threads = session.searchChats(frame, conversations, anonymous).associateBy { it.id }
        val projected =
            matches
                .mapNotNull {
                    frame.attach(it, threads[it.thread], request.filters)
                }.distinctBy { it.address.key }
        currentCoroutineContext().ensureActive()
        if (!visible(frame) || session.state.value !== frame || !queries.complete(request, projected)) return false
        published = queries.results
        response = request
        searches = queries.recent
        emptyResponse = rows.isEmpty()
        return true
    }

    /** Rows stay visible during debounce. Only the active request may submit a result. */
    fun accepting(
        frame: SessionState,
        input: CharSequence,
        scope: SearchScope,
    ): Boolean {
        val request = response ?: return false
        return visible(frame) && session.state.value === frame && !minimized && reading == null &&
            request.filters == scope && request.text.contentEquals(input)
    }

    fun open(row: FoundRow): Boolean {
        val frame = session.state.value
        if (minimized || !visible(frame) || rows.none { it === row }) return false
        if (row.current(frame) == null || session.state.value !== frame) return false
        if (row.address.earlier != null) {
            reading = row
            return true
        }
        minimized = true
        navigation.open(row.address.thread, row.address.seq)
        return true
    }

    suspend fun context(row: FoundRow): List<HistoryItem> {
        val frame = session.state.value
        if (!visible(frame) || row !== reading) return emptyList()
        val selected = row.address.earlier ?: return emptyList()
        val items =
            session.history(row.address.thread).filter { it.visibleIn(selected.episode) }
        if (session.state.value !== frame || row !== reading || !visible(frame)) return emptyList()
        return items.takeIf { rows -> rows.any { it.seq == selected.seq && it.item === selected.item } }.orEmpty()
    }

    fun leaveHistory() {
        reading = null
    }

    fun minimize() {
        if (visible(session.state.value)) minimized = true
    }

    fun restore() {
        if (!visible(session.state.value)) return
        navigation.restore()
        minimized = false
    }

    override fun close() {
        closed = true
        reading = null
        response = null
        queries.clear()
        searches = emptyList()
        published = emptyList()
        emptyResponse = false
    }

    private companion object {
        const val RECENT_LIMIT = 10
    }
}

/** Use the engine index off the UI thread. Only a live, revealed row may supply the display category. */
internal suspend fun PhoneSearch.lookup(
    request: SearchRequest<SearchScope>,
    state: SessionState,
): List<SearchAddress> {
    prepareHistory()
    val scope = request.filters
    return query(request.text, scope.from, scope.to, scope.thread).mapNotNull { match ->
        val rows = state.view.worded(OpContext.InThread(match.thread))
        val source = match.earlier?.item ?: rows.getOrNull(rows.binarySearchBy(match.seq) { it.seq })
        val item = source as? Item.Bubble ?: return@mapNotNull null
        SearchAddress(match.thread, match.seq.toLong(), match.offsets, item.body.searchKind(), match)
    }
}

private fun SessionState.attach(
    address: SearchAddress,
    thread: SearchChat?,
    scope: SearchScope,
): FoundRow? {
    if (thread == null && address.earlier == null) return null
    val source = bubble(address) ?: return null
    if (!address.matches(scope, source)) return null
    val file = address.archiveName(thread, source)
    if (file != null) return FoundRow(address, file, source, this)
    if (thread?.kind == ThreadKind.ARCHIVE) return null
    val heading = thread?.title ?: source.at?.date?.format() ?: return null
    return FoundRow(address, heading, source)
}

private fun SearchAddress.archiveName(
    thread: SearchChat?,
    source: Item.Bubble,
): String? = if (earlier == null && source.archived()) thread?.archive else null

private fun SearchAddress.matches(
    scope: SearchScope,
    source: Item.Bubble,
): Boolean {
    if (kind != source.body.searchKind() || !scope.permits(thread, source)) return false
    return scope.from != null || scope.to != null || text(source).isNotBlank()
}

private fun HistoryItem.visibleIn(number: Int): Boolean =
    history && episode == number && item is Item.Bubble && item.seq >= FIRST_MESSAGE

private const val FIRST_MESSAGE = 1L

private fun SessionState.bubble(address: SearchAddress): Item.Bubble? {
    val past = address.earlier
    if (past != null) {
        if (!past.history || past.episode >= episode.episode || past.seq.toLong() != address.seq) return null
        return past.item as? Item.Bubble
    }
    // Seeded rows precede the first live message. The exact key must still exist in this revealed thread.
    if (address.seq > view.revealed.toLong()) return null
    val items = view.worded(OpContext.InThread(address.thread))
    return items.getOrNull(items.binarySearchBy(address.seq) { it.seq.toLong() }) as? Item.Bubble
}

private fun Body.searchKind(): SearchKind =
    when (this) {
        is Body.Media -> SearchKind.MEDIA
        is Body.Doc -> SearchKind.DOCUMENT
        is Body.Text, is Body.Forward -> SearchKind.MESSAGE
    }
