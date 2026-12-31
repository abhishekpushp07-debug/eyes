package studio.ui.hub

import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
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
    private val failures = Channel<String>(Channel.BUFFERED)
    public val state: StateFlow<HubState> = current.asStateFlow()
    public val changeFailures: Flow<String> = failures.receiveAsFlow()

    init {
        refresh()
    }

    /** [begin] is another way into the same title. Both share the one touch that opens it. */
    public fun open(
        title: TitleId,
        begin: (TitleId) -> Unit = onOpen,
    ) {
        if (installed(title) && opening.compareAndSet(false, true)) begin(title)
    }

    /** A failed boot can immediately show its error on the existing shelf. */
    public fun returned() {
        opening.set(false)
        refresh()
    }

    /** Keep the phone visible until the first library frame can show the flushed save. */
    public suspend fun returnToLibrary() {
        update { null }
        opening.set(false)
    }

    public fun refresh() {
        load { null }
    }

    public fun restartEpisode(title: TitleId) {
        if (installed(title)) load { refused(RESTART_FAILED) { source.restartEpisode(title) } }
    }

    public fun reset(title: TitleId) {
        if (installed(title)) load { refused(RESET_FAILED) { source.reset(title) } }
    }

    private fun installed(id: TitleId): Boolean =
        (current.value as? HubState.Ready)?.titles?.any { it.id == id } == true

    private fun load(change: suspend () -> String?) {
        scope.launch { update(change) }
    }

    private suspend fun update(change: suspend () -> String?) {
        writer.withLock {
            val failure = change()
            current.value =
                try {
                    source.load()
                } catch (_: IOException) {
                    HubState.Error
                }
            if (failure != null) failures.trySend(failure)
        }
    }

    private suspend fun refused(
        notice: String,
        change: suspend () -> Boolean,
    ): String? =
        try {
            notice.takeUnless { change() }
        } catch (_: IOException) {
            notice
        }
}

private const val RESTART_FAILED = "The episode couldn't be restarted. Nothing was changed."
private const val RESET_FAILED = "Progress couldn't be reset. Nothing was changed."
