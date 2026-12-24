package studio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.channels.Channel
import studio.engine.director.Pace
import studio.engine.session.CatalogItem
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.platform.Quality
import studio.platform.Settings
import studio.platform.SettingsStore
import studio.ui.hub.HubProgress
import studio.ui.hub.HubQuality
import studio.ui.hub.HubSettings
import studio.ui.hub.HubSource
import studio.ui.hub.HubState
import studio.ui.hub.HubTitle
import studio.ui.kit.components.Toast

/** The controller serializes reads and writes. Consume the startup snapshot only once. */
internal class HubBridge(
    graph: AppGraph,
    private val restart: suspend (TitleId) -> Boolean,
    private val erase: suspend (TitleId) -> Boolean,
    initial: Outcome<PersistentList<CatalogItem>>? = null,
) : HubSource {
    private val catalog = graph.catalog
    private val settings = graph.settings
    private val source = graph.packs as? AssetPackSource
    private var first = initial

    override suspend fun load(): HubState {
        val snapshot = first ?: catalog.load()
        first = null
        val entries = snapshot.getOrNull() ?: return HubState.Error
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
        return HubState.Ready(titles.toPersistentList(), settings.state.value.lastTitle)
    }

    override suspend fun restartEpisode(id: TitleId): Boolean = restart(id)

    override suspend fun reset(id: TitleId): Boolean {
        if (!erase(id)) return false
        if (settings.state.value.lastTitle != id) return true
        return settings.update { if (it.lastTitle == id) it.copy(lastTitle = null) else it }
    }
}

internal fun Settings.toHubSettings(): HubSettings =
    HubSettings(
        fast = pace == Pace.FAST,
        autoSend = autoSend,
        haptics = haptics,
        soundEnabled = soundEnabled,
        lightHaptics = lightHaptics,
        objects3d = objects3d,
        interfaceVolume = interfaceVolume,
        voiceVolume = voiceVolume,
        ambienceVolume = ambienceVolume,
        reduceMotion = reduceMotion,
        textSizeStep = textSizeStep,
        quality = HubQuality.valueOf(quality.name),
    )

internal suspend fun SettingsStore.writeHubSettings(settings: HubSettings): Boolean =
    update { current ->
        current.copy(
            pace = if (settings.fast) Pace.FAST else Pace.NORMAL,
            autoSend = settings.autoSend,
            haptics = settings.haptics,
            soundEnabled = settings.soundEnabled,
            lightHaptics = settings.lightHaptics,
            objects3d = settings.objects3d,
            interfaceVolume = settings.interfaceVolume,
            voiceVolume = settings.voiceVolume,
            ambienceVolume = settings.ambienceVolume,
            reduceMotion = settings.reduceMotion,
            textSizeStep = settings.textSizeStep,
            quality = Quality.valueOf(settings.quality.name),
        )
    }

internal val canResetTitles: Boolean get() = true

internal fun RootHost.hubSource(startup: StartupData): HubSource = HubBridge(graph, ::restart, ::reset, startup.catalog)

@Composable
internal fun PreferenceHost(
    host: RootHost,
    content: @Composable (HubSettings, (HubSettings) -> Unit) -> Unit,
) {
    val store = host.graph.settings
    val stored by store.state.collectAsState()
    var local by remember(store) { mutableStateOf(stored.toHubSettings()) }
    var failed by remember(store) { mutableStateOf(false) }
    // A drag may outpace disk IO. Serialize writes and retain the latest complete preference set.
    val writes = remember(store) { Channel<HubSettings>(Channel.CONFLATED) }
    LaunchedEffect(writes) {
        for (next in writes) {
            val saved = store.writeHubSettings(next)
            if (local == next) {
                failed = !saved
                if (!saved) {
                    local = store.state.value.toHubSettings()
                    host.applySessionSettings(next, local)
                }
            }
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        content(local) { next ->
            host.applySessionSettings(local, next)
            local = next
            writes.trySend(next)
        }
        if (failed) Toast("Settings couldn’t be saved. Try again.")
    }
}
