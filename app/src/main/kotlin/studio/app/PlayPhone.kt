package studio.app

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.LocalDirectedCues
import studio.ui.phone.shell.LocalLockWallpaperImage
import studio.ui.phone.shell.LocalLockWallpaperMotion
import studio.ui.phone.shell.MessageLinks
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneTools
import studio.ui.phone.shell.StoryPhone
import kotlin.coroutines.ContinuationInterceptor

private const val INITIAL_ATTEMPT = 0

private data class LoadedEpisode(
    val pack: EpisodePack?,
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
    current: State<RootState>,
    selection: State<TitlePack?>,
    background: State<LockWallpaper?>,
    leave: () -> Unit,
) {
    val route = current.value
    val title = selection.value
    if (route !is RootState.InTitle || title == null || route.titleId != title.manifest.id) {
        PhonePreview(title?.manifest?.name.orEmpty(), true, { background.value }) { host.settingsVisible.value = true }
        return
    }
    val source = remember(route.session, title) { PhonePlayback(route.session, title) }
    MountedPhone(host, source, { background.value }, leave)
}

@Composable
private fun MountedPhone(
    host: RootHost,
    source: PhonePlayback,
    background: () -> LockWallpaper?,
    leave: () -> Unit,
) {
    val owner = source.owner
    val title = source.title
    val updates = remember(owner) { owner.state.map { it.visiblePlayback() }.distinctUntilChanged() }
    val playback by updates.collectAsState(owner.state.value.visiblePlayback())
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val images = rememberImages(host)
    key(owner, playback, title) {
        val frame = remember { owner.state.value }
        val feedback = LocalTitleFeedback.current
        if (frame.playback != playback || frame.status == SessionStatus.BOOTING || feedback == null) {
            PhonePreview(title.manifest.name, true, background, leave)
        } else {
            val pack = loadedEpisode(host.graph, frame, title, background, leave)?.pack
            if (pack != null) {
                val phone =
                    remember(pack, lifecycle, images, feedback) {
                        val audio = AppAudio(lifecycle, host.graph.packs, images, feedback.audio)
                        host.installPhone(owner, title, pack, audio, images)
                    }
                val wallpaper = background()
                val motion = remember(wallpaper) { wallpaper?.motion() ?: Modifier }
                CompositionLocalProvider(
                    LocalLockWallpaperImage provides { background()?.image },
                    LocalLockWallpaperMotion provides motion,
                    LocalDirectedCues provides true,
                ) {
                    StoryPhone(
                        phone,
                        { background()?.home },
                        remember(feedback) { feedback.router::signal },
                        leave,
                        feedback.cues.shell,
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberImages(host: RootHost): AppImages {
    val graph = host.graph
    val context = LocalContext.current.applicationContext
    val images =
        remember(graph, context) {
            val io = requireNotNull(graph.dispatchers.io[ContinuationInterceptor] as? CoroutineDispatcher)
            AppImages(context, graph.packs, io, graph.recovery.rendering.lowQuality)
        }
    DisposableEffect(images) { onDispose(images::close) }
    return images
}

@Composable
private fun loadedEpisode(
    graph: AppGraph,
    frame: SessionState,
    title: TitlePack,
    wallpaper: () -> LockWallpaper?,
    leave: () -> Unit,
): LoadedEpisode? {
    var attempt by remember { mutableIntStateOf(INITIAL_ATTEMPT) }
    return key(attempt) {
        val result by produceState<LoadedEpisode?>(null) {
            value =
                withContext(graph.dispatchers.io) {
                    LoadedEpisode(graph.cache.find(frame.episode, title))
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
    val models = viewerMedia(title, pack, owner, images, graph.packs)
    val details = ProofLinks(owner, links::openEvidence)
    val tools = PlaybackTools(links, graph.dispatchers.default, feedback, images, models = models)
    val plugins = PluginWiring.install(title, pack, owner, tools, details)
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
