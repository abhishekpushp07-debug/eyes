package studio.app

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import studio.apps.chat.ChatServices
import studio.apps.chat.ChatTools
import studio.apps.evidence.drop.EvidenceDockTab
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.surfaces.search.SearchEntry
import studio.surfaces.search.SearchFeedback
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.MessageLinks
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneTools
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shell.StoryPhone
import kotlin.coroutines.ContinuationInterceptor

private const val INITIAL_ATTEMPT = 0

private data class LoadedEpisode(
    val pack: EpisodePack?,
    val overrides: ShellCueOverrides,
)

private fun SessionState.visiblePlayback(): Long? = playback.takeUnless { status == SessionStatus.BOOTING }

/** This playback keeps the same session identity and verified pack. Changes arrive on the session flow. */
@Stable
internal class PhonePlayback(
    val owner: TitleSession,
    val title: TitlePack,
)

/** The loader owns the verified episode. A cache eviction can trigger a fresh read, never a second writer. */
@Composable
internal fun PlayPhone(
    host: RootHost,
    source: PhonePlayback,
    wallpaper: () -> ImageBitmap?,
    leave: () -> Unit,
) {
    val owner = source.owner
    val title = source.title
    val graph = host.graph
    val updates = remember(owner) { owner.state.map { it.visiblePlayback() }.distinctUntilChanged() }
    val playback by updates.collectAsState(owner.state.value.visiblePlayback())
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val images =
        remember(graph, context) {
            val io = requireNotNull(graph.dispatchers.io[ContinuationInterceptor] as? CoroutineDispatcher)
            AppImages(context, graph.packs, io, graph.recovery.rendering.lowQuality)
        }
    DisposableEffect(images) { onDispose(images::close) }
    key(owner, playback, title) {
        val frame = remember { owner.state.value }
        if (frame.playback != playback || frame.status == SessionStatus.BOOTING) {
            PhonePreview(title.manifest.name, true, wallpaper, leave)
        } else {
            val loaded = loadedEpisode(graph, frame, title, wallpaper, leave)
            val pack = loaded?.pack
            if (pack != null) {
                val phone =
                    remember(pack, lifecycle, images) {
                        val audio = AppAudio(context, lifecycle, graph.packs, images)
                        host.installPhone(owner, title, pack, audio, images)
                    }
                StoryPhone(phone, wallpaper, rememberSignals(), leave, loaded.overrides)
            }
        }
    }
}

@Composable
private fun loadedEpisode(
    graph: AppGraph,
    frame: SessionState,
    title: TitlePack,
    wallpaper: () -> ImageBitmap?,
    leave: () -> Unit,
): LoadedEpisode? {
    var attempt by remember { mutableIntStateOf(INITIAL_ATTEMPT) }
    return key(attempt) {
        val result by produceState<LoadedEpisode?>(null) {
            value =
                withContext(graph.dispatchers.io) {
                    LoadedEpisode(graph.cache.find(frame.episode, title), graph.packs.shellOverrides(title))
                }
        }
        val pack = result?.pack
        if (result == null) {
            PhonePreview(title.manifest.name, true, wallpaper, leave)
        } else if (pack == null) {
            StoryProblem("PACK", { attempt++ }, leave)
        }
        result
    }
}

private fun RootHost.installPhone(
    owner: TitleSession,
    title: TitlePack,
    pack: EpisodePack,
    audio: AppAudio,
    images: AppImages,
): PhoneInstallation {
    val links = MessageLinks()
    val feedback = SearchFeedback(owner)
    val details = ProofLinks(owner, links::openEvidence)
    val tools = PlaybackTools(links, graph.dispatchers.default, feedback, images, details = details)
    val plugins = PluginWiring.install(title, pack, owner, tools)
    val phoneTools = PhoneTools(graph.clock, links, feedback.choices) { playbackDock(it) }
    val search = SearchEntry(owner, title, tools.background, links::openFromChat, feedback)
    return PhoneInstallation(owner, title, plugins, phoneTools) {
        val media = audio.forSession(owner, title, pack)
        val chatTools =
            ChatTools(
                preferences.value.autoSend,
                InstalledProof(pack, media, owner.selectors, tools.recent, details),
                tools.background,
            ) { thread, close ->
                search.Show(thread, close)
            }
        ChatServices(owner, pack, media, media, chatTools)
    }
}

@Composable
private fun rememberSignals(): (String) -> Unit {
    val system = LocalHapticFeedback.current
    val play = LocalHapticPlayer.current
    val haptics = Studio.haptics
    return remember(system, play, haptics) {
        { token ->
            val spec =
                when (token) {
                    "tick" -> haptics.tick
                    "soft" -> haptics.soft
                    "confirm" -> haptics.confirm
                    "reject" -> haptics.reject
                    "thud" -> haptics.thud
                    else -> null
                }
            if (spec != null) {
                if (play != null) play(spec) else system.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
}

@Composable
private fun BoxScope.playbackDock(host: AppPluginHost) {
    val app =
        remember(host) {
            host.title.manifest.apps
                .singleOrNull { it.kind == "evidence" }
        } ?: return
    val available by host.session.pins.collectAsState(initial = null)
    val pins = available ?: return
    EvidenceDockTab(
        count = pins.held.size + pins.saved.size,
        visible = true,
        open = { host.nav.open(app.id, AppRoute(app.id)) },
        tucked = WindowInsets.ime.getBottom(LocalDensity.current) > NO_INSET,
    )
}

private const val NO_INSET = 0
