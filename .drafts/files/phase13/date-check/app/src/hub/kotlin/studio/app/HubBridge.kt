package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import kotlinx.coroutines.launch
import studio.engine.session.PackSource
import studio.engine.session.catalog
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.platform.AssetPackSource
import studio.script.model.CatalogEntry
import studio.ui.hub.HubSettings
import studio.ui.hub.HubSource
import studio.ui.hub.HubState
import studio.ui.hub.HubTitle

/** This source tree can open packs, but has no save reader. Never infer progress from opening a page. */
internal class HubBridge(
    private val packs: PackSource,
    private var first: Outcome<List<CatalogEntry>>?,
) : HubSource {
    var lastOpened: TitleId? = null

    override suspend fun load(): HubState {
        val result = first ?: packs.catalog()
        first = null
        val items = result.getOrNull() ?: return HubState.Error
        return HubState.Ready(items.map { HubTitle(it).withDates(packs) }.toPersistentList(), lastOpened)
    }

    override suspend fun restartEpisode(id: TitleId): Boolean = false

    override suspend fun reset(id: TitleId): Boolean = false
}

internal fun HubTitle.withDates(packs: PackSource): HubTitle {
    val source = packs as? AssetPackSource ?: return this
    val days = source.episodeDates(entry, reached)
    return if (days.isEmpty()) this else copy(dates = days.toPersistentMap())
}

internal val canResetTitles: Boolean get() = false

internal fun RootHost.hubSource(startup: StartupData): HubSource {
    val source = HubBridge(graph.packs, startup.catalog)
    scope.launch {
        state.collect { route ->
            if (route is RootState.InTitle) source.lastOpened = route.titleId
        }
    }
    return source
}

@Composable
internal fun PreferenceHost(
    host: RootHost,
    content: @Composable (HubSettings, (HubSettings) -> Unit) -> Unit,
) {
    var value by remember(host) {
        val phone = host.preferences.value
        mutableStateOf(
            HubSettings(
                fast = phone.fast,
                autoSend = phone.autoSend,
                haptics = phone.haptics,
                reduceMotion = phone.reduceMotion,
                textSizeStep = phone.textSizeStep,
            ),
        )
    }
    content(value) { next ->
        host.applySessionSettings(value, next)
        value = next
        host.updatePreferences(
            PhonePreferences(next.fast, next.autoSend, next.haptics, next.reduceMotion, next.textSizeStep),
        )
    }
}
