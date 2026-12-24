package studio.app

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import studio.apps.evidence.drop.EvidenceDockTab
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.pack.TitlePack
import studio.surfaces.search.phoneSearch
import studio.ui.kit.Studio
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.MessageLinks
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.StoryPhone
import kotlin.coroutines.ContinuationInterceptor

private fun SessionState.visiblePlayback(): Long? = playback.takeUnless { status == SessionStatus.BOOTING }

/** The loader owns the verified episode. A cache eviction can trigger a fresh read, never a second writer. */
@Composable
internal fun PlayPhone(
    host: RootHost,
    owner: TitleSession,
    title: TitlePack,
    wallpaper: ImageBitmap?,
    leave: () -> Unit,
) {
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
            PhonePreview(title.manifest.name, true, { wallpaper }, leave)
            return@key
        }
        val cached = remember { graph.cache.find(frame.episode, title) }
        val episode by produceState(cached) {
            if (cached == null) {
                value = withContext(graph.dispatchers.io) { graph.packs.episode(frame.episode).getOrNull() }
            }
        }
        val pack = episode
        if (pack == null) {
            PhonePreview(title.manifest.name, true, { wallpaper }, leave)
            return@key
        }
        val phone =
            remember(pack, lifecycle, images) {
                val audio = AppAudio(context, lifecycle, graph.packs, images)
                val links = MessageLinks()
                val plugins = PluginWiring.install(title, pack, owner, links, images)
                PhoneInstallation(owner, title, plugins, graph.clock, links, dock = { playbackDock(it) }) {
                    val media = audio.forSession(owner, title, pack)
                    ChatServices(
                        owner,
                        pack,
                        media,
                        media,
                        host.preferences.value.autoSend,
                        proof = InstalledProof(pack, media),
                        search = { thread, close ->
                            phoneSearch(owner, title, { id, seq ->
                                close()
                                links.openFromChat(id, seq)
                            }, thread)
                        },
                    )
                }
            }
        StoryPhone(phone, wallpaper, rememberSignals(), leave)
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
        tucked = WindowInsets.ime.getBottom(LocalDensity.current) > 0,
    )
}
