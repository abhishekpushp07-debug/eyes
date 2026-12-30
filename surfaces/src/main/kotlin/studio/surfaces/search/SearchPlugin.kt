package studio.surfaces.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import studio.engine.query.selectors
import studio.engine.search.PhoneSearch
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.anonymousThreads
import studio.surfaces.searchCount
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.ToolAnswer
import studio.ui.phone.shell.rememberToolAnswer
import kotlin.coroutines.CoroutineContext

/** The shell owns navigation. The search surface hands it only an address in the current revealed view. */
public fun searchSurface(
    session: TitleSession,
    title: TitlePack,
    background: CoroutineContext,
    jump: (ThreadId, Int) -> Unit,
    feedback: SearchFeedback,
): SurfacePlugin = SearchPlugin(session, title, background, jump, feedback)

/** The chat entry is read-only. Only the modal search can report misses or submit a result. */
@Stable
public class SearchEntry(
    private val session: TitleSession,
    private val title: TitlePack,
    private val background: CoroutineContext,
    private val jump: (ThreadId, Int) -> Unit,
    feedback: SearchFeedback,
) {
    init {
        require(feedback.attachedTo(session))
    }

    @Composable
    public fun Show(
        thread: ThreadId?,
        close: () -> Unit,
    ) {
        val frame by session.state.collectAsState()
        val memory =
            remember(this, frame.playback, thread) {
                SearchMemory(frame.playback, null, background, initialThread = thread)
            }
        memory.show(session, title, { id, seq ->
            close()
            jump(id, seq)
        }, null)
    }
}

private class SearchPlugin(
    private val session: TitleSession,
    private val title: TitlePack,
    private val background: CoroutineContext,
    private val jump: (ThreadId, Int) -> Unit,
    private val feedback: SearchFeedback,
) : SurfacePlugin {
    init {
        require(feedback.attachedTo(session))
    }

    override val kind = "search"
    private var saved: SearchMemory? = null

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        if (request.kind != kind || !frame.stillAsks(request.interaction.index)) return
        val memory =
            remember(session, frame.playback, request.interaction.index) {
                saved?.takeIf { it.playback == frame.playback && it.interaction == request.interaction.index }
                    ?: SearchMemory(frame.playback, request.interaction.index, background, feedback).also { saved = it }
            }
        memory.show(session, title, jump, host)
    }
}

@Composable
private fun SearchMemory.show(
    session: TitleSession,
    title: TitlePack,
    jump: (ThreadId, Int) -> Unit,
    host: SurfaceHost<Target>?,
) {
    val frame by session.state.collectAsState()
    val latestJump by rememberUpdatedState(jump)
    val anonymous = remember(title) { title.cast.anonymousThreads() }
    val page =
        remember(session, this, anonymous) {
            SearchResults(session, SearchSurface { id, seq -> latestJump(id, seq.toInt()) }, anonymous)
        }
    val index = remember(page) { PhoneSearch(session, title) }
    DisposableEffect(page) {
        onDispose {
            page.close()
            index.close()
        }
    }
    if (!page.lies(frame)) return
    val rows by remember(session) { session.selectors.threadRows }.collectAsState(persistentListOf())
    val threads = remember(rows, frame, anonymous) { session.searchChats(frame, rows, anonymous) }
    // The days of the last frame stand until the new ones are read. Without them his window would close under his question.
    var days by remember(index) { mutableStateOf(emptySet<StoryDate>()) }
    LaunchedEffect(index, frame, pickingTime) {
        if (!pickingTime || !page.visible(frame)) return@LaunchedEffect
        val available = withContext(background) { index.days().toSet() }
        if (session.state.value !== frame) return@LaunchedEffect
        days = available
        time = time?.takeIf { it.day in available } ?: available.lastOrNull()?.let { TimeSearch(it) }
        if (time == null) pickingTime = false
    }
    searchPanel(page, index, threads, days, host)
}

/** Retain only the user controls when the app navigates away. Re-query the current view on return. */
private class SearchMemory(
    val playback: Long,
    val interaction: Int?,
    val background: CoroutineContext,
    val feedback: SearchFeedback? = null,
    initialThread: ThreadId? = null,
) {
    val input = TextFieldState()
    var thread by mutableStateOf(initialThread)
    var kind by mutableStateOf<SearchKind?>(null)
    var time by mutableStateOf<TimeSearch<StoryDate>?>(null)
    var pickingTime by mutableStateOf(false)
}

@Composable
private fun SearchMemory.searchPanel(
    page: SearchResults,
    index: PhoneSearch,
    threads: ImmutableList<SearchChat>,
    days: Set<StoryDate>,
    host: SurfaceHost<Target>?,
) {
    // A full-screen roaming tool must release its overlay so the player can read the chat underneath.
    if (page.minimized && host != null) LaunchedEffect(host) { host.dismiss() }
    var misses by remember(page) { mutableIntStateOf(FIRST) }
    LaunchedEffect(misses) {
        if (misses > FIRST) {
            delay(MISS_MS)
            misses = FIRST
        }
    }
    val window = time?.takeIf { it.day in days }
    val answer =
        if (host == null || interaction == null) {
            null
        } else {
            answer(host, page.session.rememberToolAnswer(interaction, host)) { misses++ }
        }
    val words = Studio.lexicon
    val headings = remember(threads) { threads.associateBy { it.id } }
    val actions =
        SearchActions(
            index,
            background,
            avatar = { thread ->
                val row = headings[thread]
                searchAvatar(thread, row?.title, row?.kind)
            },
            chips = filters(threads, words),
            answer = answer,
        )
    val controls =
        TimeControls(
            days,
            index::countBetween,
            { time = it },
            { words.text(if (it == Handle.START) LexKeys.SEARCH_FROM else LexKeys.SEARCH_TO) },
            words::searchCount,
        )
    panel(page, actions, controls, window, misses > FIRST)
}

private fun SearchMemory.answer(
    host: SurfaceHost<Target>,
    give: ToolAnswer,
    missed: () -> Unit,
): SearchAnswer {
    val miss = { frame: SessionState ->
        feedback?.record(frame)
        missed()
    }
    return SearchAnswer(miss, { accepted -> if (accepted) host.dismiss() }, SearchWord(give, miss))
}

@Composable
private fun SearchMemory.panel(
    page: SearchResults,
    actions: SearchActions,
    controls: TimeControls,
    window: TimeSearch<StoryDate>?,
    missed: Boolean,
) {
    searchLayer(page.minimized, interaction == null, page::minimize) {
        if (!page.minimized && window != null) {
            TimeStrip(window, controls)
        }
        if (!page.minimized && missed) {
            Text(feedback?.missLine() ?: Studio.lexicon.text(LexKeys.TOOL_MISS_DEFAULT), style = Studio.type.label)
        }
        ConversationSearch(page, scope(window), actions, input)
    }
}

private fun SearchMemory.scope(window: TimeSearch<StoryDate>?) =
    SearchScope(
        thread,
        kind,
        window?.let { StoryInstant(it.day, StoryClock(it.start)) },
        window?.let { StoryInstant(it.day, StoryClock(it.end)) },
    )

private fun SearchMemory.filters(
    threads: ImmutableList<SearchChat>,
    words: Lexicon,
): ImmutableList<FilterChip> {
    val conversation = threads.firstOrNull { it.id == thread }
    return persistentListOf(
        FilterChip(words.text(LexKeys.SEARCH_TIME), pickingTime) {
            pickingTime = !pickingTime
            if (!pickingTime) time = null
        },
        FilterChip(conversation?.title ?: words.text(LexKeys.SEARCH_CONVERSATION), conversation != null) {
            thread = threads.getOrNull(threads.indexOfFirst { it.id == thread }.inc())?.id
        },
        FilterChip(words.text(kind?.label ?: LexKeys.SEARCH_KIND), kind != null) {
            kind = SearchKind.entries.getOrNull(kind?.ordinal?.inc() ?: FIRST)
        },
    )
}

private const val FIRST = 0
private const val MISS_MS = 2_000L
