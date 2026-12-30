package studio.app

import android.content.Context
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
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import studio.app.book3.AroundPhone
import studio.app.book3.LocalPlayerClock
import studio.app.book3.P54Wiring
import studio.app.book3.PlayerClock
import studio.app.book3.PlayingTitle
import studio.apps.chat.ChatServices
import studio.apps.chat.ChatTools
import studio.apps.evidence.drop.PlaybackDock
import studio.apps.evidence.drop.PlaybackEvidenceDock
import studio.apps.files.doc.TypedPagePreview
import studio.engine.phone.Phones
import studio.engine.phone.on
import studio.engine.query.selectors
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.surfaces.search.SearchEntry
import studio.surfaces.search.SearchFeedback
import studio.ui.kit.LocalOpenSettings
import studio.ui.kit.effects.DeviceTier
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.phone.lock.EpisodePhone
import studio.ui.phone.plugin.FilmServices
import studio.ui.phone.plugin.LocalDirectedCues
import studio.ui.phone.plugin.LocalEvidenceAnchors
import studio.ui.phone.plugin.PhotoServices
import studio.ui.phone.plugin.VideoServices
import studio.ui.phone.shell.LocalLockWallpaperImage
import studio.ui.phone.shell.LocalLockWallpaperMotion
import studio.ui.phone.shell.LocalPhoneSets
import studio.ui.phone.shell.LocalPhoneTitle
import studio.ui.phone.shell.MessageLinks
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneTools
import studio.ui.phone.shell.Steady
import kotlin.coroutines.ContinuationInterceptor

private const val INITIAL_ATTEMPT = 0

private data class LoadedEpisode(
    val pack: EpisodePack?,
)

private fun AppGraph.playbackImages(
    context: Context,
    lowQuality: Boolean,
): AppImages {
    val io = requireNotNull(dispatchers.io[ContinuationInterceptor] as? CoroutineDispatcher)
    return AppImages(context, packs, io, lowQuality || recovery.rendering.lowQuality)
}

private fun SessionState.visiblePlayback(): Long? = playback.takeUnless { status == SessionStatus.BOOTING }

/** This playback keeps the same session identity and verified pack. Changes arrive on the session flow. */
@Stable
internal class PhonePlayback(
    val owner: TitleSession,
    val title: TitlePack,
)

/**
 * Everybody under the name that the phone in hand has saved for them (P52.19). Where it calls everybody as the title does,
 * the same playback stays, and nothing is drawn anew.
 */
@Composable
internal fun PhonePlayback.asSavedOnThisPhone(): PhonePlayback {
    val changes = remember(this) { owner.state.map { Phones.inHand(it)?.phone }.distinctUntilChanged() }
    val phone by changes.collectAsState(Phones.inHand(owner.state.value)?.phone)
    return remember(this, phone) {
        phone?.let(title::on)?.takeIf { it !== title }?.let { PhonePlayback(owner, it) } ?: this
    }
}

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
    key(Steady(owner), playback, Steady(title)) {
        val frame = remember { owner.state.value }
        val feedback = LocalTitleFeedback.current
        if (frame.playback != playback || frame.status == SessionStatus.BOOTING || feedback == null) {
            PhonePreview(title.manifest.name, true, background, leave)
        } else {
            val pack = loadedEpisode(host.graph, frame, title, background, leave)?.pack
            if (pack != null) {
                val dock = remember(pack) { source.evidenceDock(pack) }
                val media = rememberMedia(host, source, pack, images)
                val at =
                    remember(pack, lifecycle, media, feedback) { host.graph.playingTitle(source, pack, media) }
                val phone =
                    remember(at) {
                        val audio = AppAudio(lifecycle, host.graph.packs, images, feedback.audio)
                        host.installPhone(at, audio, dock)
                    }
                CompositionLocalProvider(
                    LocalLockWallpaperImage provides { background()?.image },
                    LocalLockWallpaperMotion provides rememberLockMotion(background()),
                    LocalDirectedCues provides true,
                    LocalPhoneSets provides rememberPhoneSets(host.graph, title, feedback.cues, background),
                    LocalOpenSettings provides host::openPlayerSettings,
                    LocalPlayerClock provides remember(host) { PlayerClock(host.graph.settings, host.scope) },
                    LocalEvidenceAnchors provides dock.anchors,
                ) {
                    FramedPhone(at.asSavedOnThisPhone(source), phone, feedback, background, leave)
                }
            }
        }
    }
}

/**
 * Only what stands around the phone is named anew when another one is taken up. The installation goes on, or nobody would see
 * the change of hands: it carries the movement, its sounds and its line for a reader.
 */
@Composable
private fun PlayingTitle.asSavedOnThisPhone(source: PhonePlayback): PlayingTitle {
    val shown = source.asSavedOnThisPhone()
    return remember(this, shown) { named(shown.title) }
}

@Composable
private fun FramedPhone(
    at: PlayingTitle,
    phone: PhoneInstallation,
    feedback: Feedback,
    background: () -> LockWallpaper?,
    leave: () -> Unit,
) {
    AroundPhone(at) {
        EpisodePhone(
            phone,
            { background()?.home },
            remember(feedback) { feedback.router::signal },
            leave,
            feedback.cues.shell,
        )
    }
}

@Composable
internal fun rememberLockMotion(value: LockWallpaper?): Modifier = remember(value) { value?.motion() ?: Modifier }

@Composable
private fun rememberImages(host: RootHost): AppImages {
    val graph = host.graph
    val context = LocalContext.current.applicationContext
    val lowQuality = LocalDeviceTier.current == DeviceTier.LOW
    val images = remember(graph, context, lowQuality) { graph.playbackImages(context, lowQuality) }
    DisposableEffect(images) { onDispose(images::close) }
    DisposableEffect(host, images) {
        val mounted = host.watchImageTrim(images::trim)
        onDispose(mounted::close)
    }
    return images
}

@Composable
private fun rememberMedia(
    host: RootHost,
    source: PhonePlayback,
    pack: EpisodePack,
    images: AppImages,
): PlaybackMedia {
    val packs = host.graph.packs
    val video = P54Wiring.rememberVideo(host, source)
    return remember(pack, images, video) {
        PlaybackMedia(images, viewerMedia(source.title, pack, source.owner, images, packs), packs, video)
    }
}

private fun PhonePlayback.evidenceDock(pack: EpisodePack) =
    PlaybackDock(owner, title.manifest) { id ->
        pack.pins.singleOrNull { it.id == id }?.title ?: id.value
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

private fun AppGraph.playingTitle(
    source: PhonePlayback,
    pack: EpisodePack,
    media: PlaybackMedia,
): PlayingTitle {
    val owner = source.owner
    val links = MessageLinks()
    val tools = PlaybackTools(links, dispatchers.default, SearchFeedback(owner), media)
    return PlayingTitle(source.title, pack, owner, tools, ProofLinks(owner, links::openEvidence))
}

private fun RootHost.installPhone(
    at: PlayingTitle,
    audio: AppAudio,
    dock: PlaybackDock,
): PhoneInstallation {
    val owner = at.owner
    val title = at.title
    val tools = at.tools
    val links = tools.links
    val phoneTools =
        PhoneTools(graph.clock, links, tools.feedback.choices) { PlaybackEvidenceDock(it, dock) { tools.recent } }
    return PhoneInstallation(owner, title, { PluginWiring.install(at.named(it)) }, phoneTools) {
        val media = audio.forSession(owner, title, at.pack)
        val pictures =
            object : PhotoServices by media, VideoServices, FilmServices {
                override val video = P54Wiring.slot(at)
                override val films = at.films
            }
        val chatTools =
            ChatTools(
                preferences.value.autoSend,
                InstalledProof(at.pack, media, owner.selectors, tools.recent, at.details),
                tools.background,
                pagePreview = { template, excerpt -> TypedPagePreview(template, excerpt) },
            ) { thread, close ->
                val named = LocalPhoneTitle.current ?: title
                val search =
                    remember(named) {
                        SearchEntry(owner, named, tools.background, links::openFromChat, tools.feedback)
                    }
                search.Show(thread, close)
            }
        ChatServices(owner, at.pack, pictures, media, chatTools)
    }
}
