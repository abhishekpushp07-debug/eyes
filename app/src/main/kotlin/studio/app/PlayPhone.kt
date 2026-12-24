package studio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import studio.apps.chat.ChatServices
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.LocalDirectedCues
import studio.ui.phone.shell.LocalLockWallpaperMotion
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.coroutines.ContinuationInterceptor

private fun SessionState.visiblePlayback(): Long? = playback.takeUnless { status == SessionStatus.BOOTING }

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
    val owner = route.session
    val graph = host.graph
    val updates = remember(owner) { owner.state.map { it.visiblePlayback() }.distinctUntilChanged() }
    val playback by updates.collectAsState(owner.state.value.visiblePlayback())
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val images = rememberImages(host)
    key(owner, playback, title) {
        val frame = remember { owner.state.value }
        val ready = frame.playback == playback && frame.status != SessionStatus.BOOTING
        val episode = rememberEpisode(graph, frame, ready, title).value
        val wallpaper = background.value
        val feedback = LocalTitleFeedback.current
        if (episode == null || feedback == null) {
            PhonePreview(title.manifest.name, true, { wallpaper }, leave)
        } else {
            val phone =
                remember(episode, lifecycle, images, feedback) {
                    val audio = AppAudio(lifecycle, graph.packs, images, feedback.audio)
                    PhoneInstallation(owner, title, PluginWiring.build(title), graph.clock) {
                        val media = audio.forSession(owner, title, episode)
                        ChatServices(owner, episode, media, media, host.preferences.value.autoSend)
                    }
                }
            val motion = remember(wallpaper) { wallpaper?.motion() ?: Modifier }
            CompositionLocalProvider(LocalLockWallpaperMotion provides motion, LocalDirectedCues provides true) {
                StoryPhone(phone, wallpaper?.image, remember(feedback) { feedback.router::signal }, leave)
            }
        }
    }
}

@Composable
private fun rememberEpisode(
    graph: AppGraph,
    frame: SessionState,
    ready: Boolean,
    title: TitlePack,
): State<EpisodePack?> {
    val cached = remember(ready) { if (ready) graph.cache.find(frame.episode, title) else null }
    return produceState(cached, ready) {
        if (ready && cached == null) {
            value = withContext(graph.dispatchers.io) { graph.packs.episode(frame.episode).getOrNull() }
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
