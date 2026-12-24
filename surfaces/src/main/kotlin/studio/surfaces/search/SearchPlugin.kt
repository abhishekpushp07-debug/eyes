package studio.surfaces.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import studio.engine.query.ThreadRow
import studio.engine.query.selectors
import studio.engine.search.PhoneSearch
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.ThreadKind
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** The shell owns navigation. The search surface hands it only an address in the current revealed view. */
public fun searchSurface(
    session: TitleSession,
    title: TitlePack,
    jump: (ThreadId, Int) -> Unit,
): SurfacePlugin = SearchPlugin(session, title, jump)

/** The chat entry is read-only. It never mounts a host for a tool submission. */
@Composable
public fun phoneSearch(
    session: TitleSession,
    title: TitlePack,
    jump: (ThreadId, Int) -> Unit,
    thread: ThreadId? = null,
) {
    val frame by session.state.collectAsState()
    val memory = remember(session, frame.playback, thread) { SearchMemory(frame.playback, null, thread) }
    memory.show(session, title, jump, null)
}

private class SearchPlugin(
    private val session: TitleSession,
    private val title: TitlePack,
    private val jump: (ThreadId, Int) -> Unit,
) : SurfacePlugin {
    override val kind = "search"
    private var saved: SearchMemory? = null

    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val frame by session.state.collectAsState()
        if (request.kind != kind || request.interaction != frame.interaction) return
        val memory =
            remember(session, frame.playback, request.interaction.index) {
                saved?.takeIf { it.playback == frame.playback && it.interaction == request.interaction.index }
                    ?: SearchMemory(frame.playback, request.interaction.index).also { saved = it }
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
    val page =
        remember(session, this) {
            SearchResults(session, SearchSurface { id, seq -> latestJump(id, seq.toInt()) })
        }
    val index = remember(page) { PhoneSearch(session, title) }
    DisposableEffect(page) {
        onDispose {
            page.close()
            index.close()
        }
    }
    if (!page.visible(frame)) return
    val rows by remember(session) { session.selectors.threadRows }.collectAsState(persistentListOf())
    val threads = remember(rows) { rows.filterNot { it.kind == ThreadKind.ARCHIVE } }
    val days =
        remember(frame.view, threads) {
            buildSet<StoryDate> {
                for (thread in threads) {
                    for (item in frame.view.items(OpContext.InThread(thread.id))) {
                        if (item is Item.Bubble) item.at?.let { add(it.date) }
                    }
                }
            }
        }
    searchPanel(page, index, threads, days, host)
}

/** Retain only the user controls when the app navigates away. Re-query the current view on return. */
private class SearchMemory(
    val playback: Long,
    val interaction: Int?,
    initialThread: ThreadId? = null,
) {
    val input = TextFieldState()
    var thread by mutableStateOf(initialThread)
    var kind by mutableStateOf<SearchKind?>(null)
    var time by mutableStateOf<TimeSearch<StoryDate>?>(null)
}

@Composable
private fun SearchMemory.searchPanel(
    page: SearchResults,
    index: PhoneSearch,
    threads: List<ThreadRow>,
    days: Set<StoryDate>,
    host: SurfaceHost<Target>?,
) {
    var misses by remember(page) { mutableIntStateOf(FIRST) }
    LaunchedEffect(misses) {
        if (misses > FIRST) {
            delay(MISS_MS)
            misses = FIRST
        }
    }
    val conversation = threads.firstOrNull { it.id == thread }
    val window = time?.takeIf { it.day in days }
    val actions =
        SearchActions(
            index,
            avatar = { Icon(Icons.Phone, null, tint = Studio.colors.onSurfaceMedium) },
            time = FilterChip("Time", window != null) {
                time = if (window == null) days.lastOrNull()?.let { TimeSearch(it) } else null
            },
            conversation = FilterChip(conversation?.title ?: "Conversation", conversation != null) {
                thread = threads.getOrNull(threads.indexOfFirst { it.id == thread }.inc())?.id
            },
            category = FilterChip(kind?.name?.lowercase()?.replaceFirstChar { it.titlecase() } ?: "Kind", kind != null) {
                kind = SearchKind.entries.getOrNull(kind?.ordinal?.inc() ?: FIRST)
            },
            missed = { misses++ },
            completed = { accepted -> if (accepted) host?.dismiss() },
            canAnswer = host != null,
        )
    val scope =
        SearchScope(
            thread,
            kind,
            window?.let { StoryInstant(it.day, StoryClock(it.start)) },
            window?.let { StoryInstant(it.day, StoryClock(it.end)) },
        )
    val layer = if (page.minimized) Modifier else Modifier.fillMaxSize().background(Studio.colors.surface0)
    Column(layer.padding(Studio.dimens.space12)) {
        if (!page.minimized && window != null) {
            TimeStrip(
                window,
                TimeControls(days, index::countBetween, { time = it }, { if (it == Handle.START) "From" else "To" }, words.count),
            )
        }
        if (!page.minimized && misses > FIRST) {
            Text(Studio.lexicon.text(LexKeys.TOOL_MISS_DEFAULT), style = Studio.type.label)
        }
        ConversationSearch(page, scope, actions, words, retainedInput = input)
    }
}

private val words =
    SearchWords("Search", "Minimize", "Resume search", "No matches", { "$it results" }, "Use as answer", "Confirm")
private const val FIRST = 0
private const val MISS_MS = 2_000L
