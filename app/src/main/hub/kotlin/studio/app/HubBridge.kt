package studio.app

import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.ui.hub.BootProblem
import studio.ui.hub.HubProgress
import studio.ui.hub.HubSource
import studio.ui.hub.HubState
import studio.ui.hub.HubTitle
import studio.ui.hub.UnavailableTitle

/** The controller serializes reads and writes. Consume the startup snapshot only once. */
internal class HubBridge(
    graph: AppGraph,
    private val restart: suspend (TitleId) -> Boolean,
    private val erase: suspend (TitleId) -> Boolean,
    initial: LibraryListing? = null,
) : HubSource {
    private val catalog = graph.catalog
    private val settings = graph.settings
    private val source = graph.packs as? AssetPackSource
    private var first = initial

    override suspend fun load(): HubState {
        val snapshot = first ?: catalog.load()
        first = null
        val entries = snapshot.entries.getOrNull() ?: return HubState.Error
        val titles =
            entries.map { item ->
                val progress =
                    with(item.progress) {
                        HubProgress(currentEpisode, fraction, finishedEpisodes, lastPlayedMs, unreadable)
                    }
                val title = HubTitle(item.entry, progress)
                val days = source?.episodeDates(item.entry, title.reached).orEmpty()
                if (days.isEmpty()) title else title.copy(dates = days.toPersistentMap())
            }
        val unavailable = snapshot.unavailable.map { (id, issue) -> UnavailableTitle(id, issue.bootProblem()) }
        return HubState.Ready(titles.toPersistentList(), settings.state.value.lastTitle, unavailable.toPersistentList())
    }

    override suspend fun restartEpisode(id: TitleId): Boolean = restart(id)

    override suspend fun reset(id: TitleId): Boolean {
        if (!erase(id)) return false
        if (settings.state.value.lastTitle != id) return true
        settings.update { if (it.lastTitle == id) it.copy(lastTitle = null) else it }
        return true
    }
}

internal fun RootHost.hubSource(startup: StartupData): HubSource =
    HubBridge(graph, ::restart, ::reset, LibraryListing(startup.catalog, startup.unavailable))

private fun ProblemCode.bootProblem(): BootProblem =
    when (this) {
        ProblemCode.PACK_ENGINE_TOO_OLD, ProblemCode.PACK_FORMAT_TOO_NEW -> BootProblem.UPDATE
        else -> BootProblem.RETRY
    }
