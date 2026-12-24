package studio.ui.hub

import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.kernel.TitleId
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/** The app adapts its catalog, last-title preference and confirmed save operations here. */
public interface HubSource {
    public suspend fun load(): HubState

    public suspend fun restartEpisode(id: TitleId): Boolean

    public suspend fun reset(id: TitleId): Boolean
}

@Stable
public class HubController(
    private val scope: CoroutineScope,
    private val source: HubSource,
    private val onOpen: (TitleId) -> Unit,
) {
    private val opening = AtomicBoolean()
    private val writer = Mutex()
    private val current = MutableStateFlow<HubState>(HubState.Loading)
    public val state: StateFlow<HubState> = current.asStateFlow()

    init {
        refresh()
    }

    public fun open(title: TitleId) {
        if (installed(title) && opening.compareAndSet(false, true)) onOpen(title)
    }

    /** A failed boot can immediately show its error on the existing shelf. */
    public fun returned() {
        opening.set(false)
        refresh()
    }

    /** Keep the phone visible until the first library frame can show the flushed save. */
    public suspend fun returnToLibrary() {
        update { true }
        opening.set(false)
    }

    public fun refresh() {
        load { true }
    }

    public fun restartEpisode(title: TitleId) {
        if (installed(title)) load { source.restartEpisode(title) }
    }

    public fun reset(title: TitleId) {
        if (installed(title)) load { source.reset(title) }
    }

    private fun installed(id: TitleId): Boolean =
        (current.value as? HubState.Ready)?.titles?.any { it.id == id } == true

    private fun load(change: suspend () -> Boolean) {
        scope.launch { update(change) }
    }

    private suspend fun update(change: suspend () -> Boolean) {
        writer.withLock {
            current.value =
                try {
                    if (change()) source.load() else HubState.Error
                } catch (_: IOException) {
                    HubState.Error
                }
        }
    }
}
