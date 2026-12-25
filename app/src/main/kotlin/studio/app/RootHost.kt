package studio.app

import androidx.compose.runtime.Immutable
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
import studio.platform.Quality
import studio.platform.Settings
import studio.script.model.pack.TitlePack
import studio.ui.kit.effects.DeviceTier
import java.io.IOException
import studio.platform.device.DeviceTier as HardwareTier

@Immutable
internal data class PhonePreferences(
    val fast: Boolean = false,
    val autoSend: Boolean = false,
    val haptics: Boolean = true,
    val reduceMotion: Boolean = false,
    val textSizeStep: Int = NORMAL,
    val tier: DeviceTier = DeviceTier.LOW,
) {
    val textScale: Float get() =
        when (textSizeStep) {
            LARGE -> LARGE_SCALE
            EXTRA -> EXTRA_SCALE
            else -> STANDARD_SCALE
        }
}

@Stable
internal class RootHost(
    val graph: AppGraph,
    val scope: CoroutineScope,
    savedId: String?,
    private val solo: TitleId? = soloTitle,
) {
    private val holder = SessionHolder(graph, scope)
    private val current = MutableStateFlow(initialRoot(solo, savedId))
    private val loaded = MutableStateFlow<StartupData?>(null)
    private val display = MutableStateFlow<TitlePack?>(null)
    private var exiting = false
    private var pendingLink: TitleLink? = null
    private var trimImages: (() -> Unit)? = null
    private var systemReducedMotion = false
    val state: StateFlow<RootState> = current.asStateFlow()
    val startup: StateFlow<StartupData?> = loaded.asStateFlow()
    val title: StateFlow<TitlePack?> = display.asStateFlow()
    val resetPrompt = MutableStateFlow<RootState.Hub?>(null)
    val detail = MutableStateFlow<TitleId?>(null)
    var library: LibraryOwner? = null
        private set
    val settingsVisible = MutableStateFlow(false)
    val editor: SettingsEditor by lazy { SettingsEditor(this) }
    val preferences = MutableStateFlow(PhonePreferences())

    fun start(link: TitleLink?) {
        val closing = graph.closingHost
        scope.launch {
            closing?.join()
            val previous = withContext(graph.dispatchers.io) { graph.recovery.load() }
            scope.launch(graph.dispatchers.io) { graph.recovery.clearAfterStableLaunch() }
            if (previous != null) current.value = RootState.Hub()
            val selection = current.value
            val restore = (selection as? RootState.Booting)?.titleId
            val data = Startup(graph).load(restore)
            val device = withContext(graph.dispatchers.io) { graph.device }
            systemReducedMotion = device?.reduceMotion == true
            val hardware = device?.tier ?: HardwareTier.FLOOR
            preferences.value =
                graph.settings.state.value
                    .phone(hardware, graph.recovery.rendering)
            scope.launch {
                graph.settings.state.collect { preferences.value = it.phone(hardware, graph.recovery.rendering) }
            }
            // An exit can wait for disk while the catalog finishes. Back still needs its shelf.
            library = createLibrary(data)
            if (!exiting && current.value === selection && previous == null) {
                routeStartup(pendingLink ?: link, data, restore)
            }
            if (!exiting) pendingLink = null
            loaded.value = data
        }
        scope.launch {
            preferences.collect { applySettings(it) }
        }
    }

    private fun Settings.phone(
        hardware: HardwareTier,
        policy: RenderPolicy,
    ): PhonePreferences =
        PhonePreferences(
            pace == Pace.FAST,
            autoSend,
            haptics,
            reduceMotion || systemReducedMotion || !policy.effectsEnabled,
            textSizeStep,
            quality.renderTier(hardware, policy),
        )

    private fun routeStartup(
        link: TitleLink?,
        data: StartupData,
        restore: TitleId?,
    ) {
        when {
            data.catalog.getOrNull() == null -> current.value = unavailableLibrary(solo)
            link != null && solo == null -> selectPage(link, data)
            restore != null && data.restored == null -> current.value = RootState.Hub("Title not installed")
            restore != null -> boot(restore)
        }
    }

    /** Keep only the latest request while the catalog opens or a writer closes. */
    fun follow(link: TitleLink) {
        if (solo != null || graph.recovery.prompt.value != null) return
        pendingLink = link
        val data = loaded.value ?: return
        if (exiting || data.catalog.getOrNull() == null) return
        if (current.value is RootState.Hub) selectPage(link, data) else exit()
    }

    private fun selectPage(
        link: TitleLink,
        startup: StartupData,
    ) {
        pendingLink = null
        settingsVisible.value = false
        resetPrompt.value = null
        val installed = startup.catalog.getOrNull()?.map { it.entry.id }
        val destination = installed?.let { link.resolve(it) }
        detail.value = (destination as? LinkDestination.TitleScreen)?.link?.id
        current.value = RootState.Hub((destination as? LinkDestination.Hub)?.message)
    }

    fun open(id: TitleId) {
        if (current.value !is RootState.Hub || exiting) return
        resetPrompt.value = null
        current.value = current.value.next(RootEvent.Open(id))
        boot(id, advance = true)
    }

    fun leaveTitle(finish: () -> Unit) {
        val frame = (current.value as? RootState.InTitle)?.session?.state?.value
        val next = frame?.let { display.value?.nextEpisode(it) }
        exit {
            if (solo != null) {
                if (next == null) finish() else open(solo)
            }
        }
    }

    // Compose may retain an equal failure from before a retry. Bind consent to the current attempt.
    fun requestReset(failure: RootState.Hub) {
        val active = current.value as? RootState.Hub ?: return
        if (active == failure) resetPrompt.value = active
    }

    fun startOver(failure: RootState.Hub) {
        val id = failure.failedTitle ?: return
        if (exiting || current.value !== failure || failure.message != BootResult.Failure.SaveDamaged.message) return
        current.value = RootState.Booting(id)
        boot(id, clear = true)
    }

    private suspend fun clearSave(id: TitleId): Boolean =
        try {
            holder.reset(id)
        } catch (_: IOException) {
            false
        }

    private fun boot(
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
            current.value =
                if (title != null && failed) {
                    RootState.Hub(BootResult.Failure.Storage.message, title.titleId)
                } else {
                    current.value.next(RootEvent.Exit)
                }
            display.value = null
            exiting = false
            val link = pendingLink
            pendingLink = null
            if (!failed) {
                if (link != null) follow(link) else after()
            }
        }
    }

    suspend fun reset(id: TitleId): Boolean = current.value is RootState.Hub && !exiting && holder.reset(id)

    suspend fun restart(id: TitleId): Boolean = current.value is RootState.Hub && !exiting && holder.restart(id)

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

private const val NORMAL = 0
private const val LARGE = 1
private const val EXTRA = 2
private const val STANDARD_SCALE = 1f
private const val LARGE_SCALE = 1.3f
private const val EXTRA_SCALE = 1.5f

internal fun Quality.renderTier(
    hardware: HardwareTier,
    policy: RenderPolicy,
): DeviceTier =
    when {
        policy.lowQuality || this == Quality.LOW -> DeviceTier.LOW
        this == Quality.HIGH -> DeviceTier.HIGH
        hardware == HardwareTier.REFERENCE -> DeviceTier.HIGH
        hardware == HardwareTier.MID -> DeviceTier.STANDARD
        else -> DeviceTier.LOW
    }
