package studio.app

import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SaveHealth
import studio.kernel.TitleId
import studio.script.model.pack.TitlePack
import studio.ui.phone.shell.ToolMemory
import java.io.IOException

@Stable
internal class RootHost(
    val graph: AppGraph,
    val scope: CoroutineScope,
    private val savedId: String?,
    val solo: TitleId? = soloTitle,
) {
    private val holder = SessionHolder(graph, scope)
    val current = MutableStateFlow(initialRoot(solo, savedId))
    private val loaded = MutableStateFlow<StartupData?>(null)
    private val display = MutableStateFlow<TitlePack?>(null)
    var exiting = false
        private set
    var pendingLink: TitleLink? = null
    private var trimImages: (() -> Unit)? = null
    var systemReducedMotion: Boolean? = null
    val state: StateFlow<RootState> = current.asStateFlow()
    val startup: StateFlow<StartupData?> = loaded.asStateFlow()
    val title: StateFlow<TitlePack?> = display.asStateFlow()
    val resetPrompt = MutableStateFlow<RootState.Hub?>(null)
    val detail = MutableStateFlow<TitleId?>(null)
    var library: LibraryOwner? = null
        private set
    val settingsVisible = MutableStateFlow(false)

    /** Above the library, the settings and every phone, so that none of them takes his work off the table. */
    val tools = ToolMemory()
    val editor: SettingsEditor by lazy { SettingsEditor(this) }
    val preferences = MutableStateFlow(PhonePreferences())
    val forcedTier = MutableStateFlow<String?>(null)
    val previews = kotlinx.coroutines.flow.MutableSharedFlow<Pair<String, Float?>>(extraBufferCapacity = PREVIEW_BUFFER)
    var tensionGain = NO_TENSION
        private set
    val tension = studio.media.tension.TensionState(android.os.SystemClock::elapsedRealtime) { tensionGain = it }

    fun forceTier(name: String?) {
        if (BuildConfig.DEBUG) forcedTier.value = name
    }

    fun previewCue(id: String) = sample(id, null)

    fun sample(
        id: String,
        volume: Float?,
    ) {
        previews.tryEmit(id to volume)
    }

    fun start(link: TitleLink?) {
        val closing = graph.closingHost
        scope.launch {
            closing?.join()
            graph.panel?.pass(savedId)
            val previous = withContext(graph.dispatchers.io) { graph.recovery.load() }
            scope.launch(graph.dispatchers.io) { graph.recovery.clearAfterStableLaunch() }
            if (previous != null) current.value = RootState.Hub()
            val selection = current.value
            val restore = (selection as? RootState.Booting)?.titleId
            val data = Startup(graph).load(restore)
            val initialMotion = withContext(graph.dispatchers.io) { graph.device?.reduceMotion == true }
            if (systemReducedMotion == null) systemReducedMotion = initialMotion
            refreshPreferences()
            scope.launch { graph.settings.state.collect { refreshPreferences(it) } }
            // An exit can wait for disk while the catalog finishes. Back still needs its shelf.
            library = createLibrary(data)
            if (!exiting && current.value === selection && previous == null) {
                routeStartup(pendingLink ?: link, data, restore)
            }
            if (!exiting) pendingLink = null
            loaded.value = data
        }
        scope.launch { preferences.collect(::applySettings) }
        scope.launch { settingsVisible.collect(holder::cover) }
    }

    fun open(id: TitleId) = open(id, solo != null)

    fun play(id: TitleId) = open(id, (current.value as? RootState.Hub)?.failedTitle != id)

    /** Nothing is left to go on with, so the first evening begins anew. What was played goes in the same step. */
    fun playAgain(id: TitleId) = open(id, advance = false, clear = true)

    private fun open(
        id: TitleId,
        advance: Boolean,
        clear: Boolean = false,
    ) {
        if (current.value !is RootState.Hub || exiting) return
        resetPrompt.value = null
        current.value = current.value.next(RootEvent.Open(id))
        boot(id, clear, advance)
    }

    fun openPlayerSettings() {
        if (!exiting && current.value is RootState.InTitle) settingsVisible.value = true
    }

    private suspend fun clearSave(id: TitleId): Boolean =
        try {
            holder.reset(id).also { tools.forget(id) }
        } catch (_: IOException) {
            false
        }

    fun boot(
        id: TitleId,
        clear: Boolean = false,
        advance: Boolean = solo != null,
    ) {
        graph.recovery.enter(id)
        scope.launch {
            val result =
                if (clear && !clearSave(id)) {
                    BootResult.Failure.SaveDamaged
                } else {
                    holder.open(id, advance) { display.value = it }
                }
            if (exiting) return@launch
            when (result) {
                is BootResult.Failure -> {
                    graph.recovery.enter(null)
                    display.value = null
                    detail.value = null
                    library?.returned()
                    current.value = current.value.next(RootEvent.Failed(id, result.message))
                }

                is BootResult.Ready -> {
                    current.value = current.value.next(RootEvent.Ready(id, result.session))
                    applySettings(preferences.value)
                    graph.settings.update { it.copy(lastTitle = id) }
                    android.util.Log.i("Studio", "title ready")
                }
            }
        }
    }

    private fun applySettings(settings: PhonePreferences) {
        val session = (current.value as? RootState.InTitle)?.session ?: return
        session.intent(Intent.SetPace(if (settings.fast) Pace.FAST else Pace.NORMAL))
        session.setAutoSend(settings.autoSend)
    }

    fun exit(after: () -> Unit = {}) {
        if (exiting) return
        exiting = true
        scope.launch {
            holder.close()
            withContext(graph.dispatchers.io) { graph.recovery.normalExit() }
            library?.returnToLibrary()
            detail.value = null
            val title = current.value as? RootState.InTitle
            val failed = title != null && title.session.state.value.saveHealth is SaveHealth.FAILING
            val link = pendingLink
            pendingLink = null
            display.value = null
            // Before the library shows: what somebody asks for there at once must not be refused.
            exiting = false
            current.value =
                if (title != null && failed) {
                    RootState.Hub(BootResult.Failure.Storage.message, title.titleId)
                } else {
                    current.value.next(RootEvent.Exit)
                }
            if (!failed) {
                if (link != null) follow(link) else after()
            }
        }
    }

    suspend fun reset(id: TitleId): Boolean = begins(id) { holder.reset(id) }

    suspend fun restart(id: TitleId): Boolean = begins(id) { holder.restart(id) }

    private suspend fun begins(
        id: TitleId,
        anew: suspend () -> Boolean,
    ): Boolean = (current.value is RootState.Hub && !exiting && anew()).also { if (it) tools.forget(id) }

    fun onStart() {
        scope.launch { holder.start() }
    }

    fun onStop() {
        scope.launch { holder.stop() }
    }

    /** A late disposal from the previous title must not detach the current image store. */
    fun watchImageTrim(trim: () -> Unit): AutoCloseable {
        trimImages = trim
        return AutoCloseable { if (trimImages === trim) trimImages = null }
    }

    fun onTrim() {
        graph.cache.trim()
        trimImages?.invoke()
    }

    fun destroy(finishing: Boolean = false) {
        exiting = true
        trimImages = null
        val closing = graph.closingHost
        graph.closingHost =
            scope.launch {
                // Another recreation can arrive before the first writer has finished flushing.
                closing?.join()
                holder.close()
                if (finishing) withContext(graph.dispatchers.io) { graph.recovery.normalExit() }
                scope.cancel()
            }
    }
}

private const val PREVIEW_BUFFER = 1
private const val NO_TENSION = 0f
