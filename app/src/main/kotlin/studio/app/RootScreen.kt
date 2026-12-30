package studio.app

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import studio.app.book3.OutsidePhone
import studio.apps.chat.media.LocalVoiceMuted
import studio.apps.evidence.objectviewer.LocalObjectAllowance
import studio.apps.evidence.objectviewer.LocalObjects3dEnabled
import studio.engine.session.Intent
import studio.engine.session.SaveHealth
import studio.engine.session.SessionNotice
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.kernel.WallClock
import studio.platform.Settings
import studio.render.fx.LocalFxAllowance
import studio.script.model.PhoneProfile
import studio.script.model.Words
import studio.script.model.pack.TitlePack
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.Toast
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.phone.shell.LocalToolMemory

@Composable
internal fun RootScreen(
    host: RootHost,
    link: TitleLink?,
    report: () -> Unit,
    finish: () -> Unit,
) {
    DeferredStartup { host.start(link) }
    host.tools.SavedWithTheActivity()
    val route = host.state.collectAsState()
    val settings by host.settingsVisible.collectAsState()
    val preferences by host.preferences.collectAsState()
    val phone = route.value !is RootState.Hub && !settings
    PhoneFeedback(host) {
        WindowEffects(host) {
            VariantTools(host) {
                HostMotion {
                    Box(Modifier.fillMaxSize()) {
                        Box(if (phone) Modifier.clearAndSetSemantics { } else Modifier) {
                            if (soloTitle == null || !phone) OutsidePhone(host) { Library(host, report) }
                        }
                        if (phone) {
                            // The library stays composed for predictive back. Keep empty phone space inert.
                            Spacer(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures {} })
                            StudioTheme(textScale = preferences.textScale, reduceMotion = preferences.reduceMotion) {
                                PhoneMotion {
                                    TitleLayer(host, route, preferences, finish)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (soloTitle != null && route.value is RootState.InTitle) {
        LaunchedEffect(host) {
            withFrameNanos { }
            report()
        }
    }
}

@Composable
private fun TitleLayer(
    host: RootHost,
    route: State<RootState>,
    preferences: PhonePreferences,
    finish: () -> Unit,
) {
    var progress by remember { mutableFloatStateOf(REST) }
    PredictiveBackHandler { gestures ->
        try {
            gestures.collect { progress = it.progress }
            host.exit { if (soloTitle != null) finish() }
        } catch (cancelled: CancellationException) {
            progress = REST
            throw cancelled
        }
    }
    val selection = host.title.collectAsState()
    val pack by selection
    val settings = host.loadedSettings()
    val rendering = host.graph.recovery.rendering
    val profile = pack?.manifest?.phone
    val lexicon = remember(pack) { titleLexicon(pack?.lexicon, Words.of(pack?.manifest?.locale)) }
    val wallpaper = rememberWallpaper(host.graph, pack, profile, preferences.reduceMotion)
    StudioTheme(profile, profile?.dark ?: true, preferences.textScale, preferences.reduceMotion) {
        CompositionLocalProvider(
            LocalStudioLexicon provides lexicon,
            LocalVoiceMuted provides (settings?.soundEnabled != true || settings.voiceVolume == MUTED_VOLUME),
            LocalObjects3dEnabled provides rendering.allows3d(settings),
            LocalObjectAllowance provides LocalFxAllowance.current,
            LocalToolMemory provides host.tools,
        ) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = size.width * progress }) {
                val leave = { host.leaveTitle(finish) }
                SessionContent(route, host.graph.clock, leave) {
                    PhoneEffects(host, { host.tension.level.floatValue }) {
                        PlayPhone(host, route, selection, wallpaper, leave)
                    }
                }
            }
        }
    }
}

/** Retain the current still on resize. A title switch clears both layers before decoding. */
@Composable
internal fun rememberWallpaper(
    graph: AppGraph,
    pack: TitlePack?,
    look: PhoneProfile?,
    reduceMotion: Boolean,
): State<LockWallpaper?> {
    val manifest = pack?.manifest
    val home = look?.wallpaper
    val locked = look?.lockWallpaper ?: home
    val window = LocalWindowInfo.current.containerSize
    return key(graph, manifest?.id, locked, home) {
        val images =
            produceState<Wallpapers?>(null, window) {
                if (manifest != null && locked != null && window.width > EMPTY_SIZE && window.height > EMPTY_SIZE) {
                    value = graph.wallpapers(manifest.id, locked, home, window)
                }
            }
        val ready by remember(images) { derivedStateOf { images.value?.locked != null } }
        val depth =
            if (ready && !reduceMotion) {
                produceState<ImageBitmap?>(null) { value = graph.depthFor(pack, locked) }
            } else {
                null
            }
        remember(images, depth) {
            derivedStateOf { images.value?.let { LockWallpaper(it.locked, depth?.value, it.home) } }
        }
    }
}

// Solo and restored titles can show their opening frame before settings have loaded.
@Composable
private fun RootHost.loadedSettings(): Settings? {
    val loaded by startup.collectAsState()
    if (loaded == null) return null
    val settings by graph.settings.state.collectAsState()
    return settings
}

private const val MUTED_VOLUME = 0f

/** A recovery launch can require stills without persisting a change to the player's preference. */
internal fun RenderPolicy.allows3d(settings: Settings?): Boolean = scene3dEnabled && settings?.objects3d == true

/** Read only the two presentation signals. Ordinary director updates do not recompose the phone. */
@Composable
private fun SessionContent(
    route: State<RootState>,
    clock: WallClock,
    leave: () -> Unit,
    content: @Composable () -> Unit,
) {
    val session = (route.value as? RootState.InTitle)?.session
    if (session == null) {
        content()
        return
    }
    val state = session.state.collectAsState()
    val fault by remember(state) { derivedStateOf { state.value.faultCode() } }
    val notice by remember(state) { derivedStateOf { state.value.notice } }
    val health = remember(state) { derivedStateOf { state.value.saveHealth } }
    // A corrected story has ended his game and begins it anew. What he laid out in the old one is no work of the new one.
    val tables = LocalToolMemory.current
    LaunchedEffect(session, notice) {
        if (notice == SessionNotice.EPISODE_RESTARTED_BY_UPDATE) tables?.forget(session.state.value.episode.title)
    }
    val code = fault
    if (code != null) {
        Box(Modifier.fillMaxSize().safeTop().safeBottom()) {
            StoryProblem(code, { session.intent(Intent.RetryStep) }, leave)
        }
    } else {
        content()
        notice?.let {
            Box(Modifier.fillMaxSize().safeBottom(), contentAlignment = Alignment.BottomCenter) {
                RecoveryMessage(it) { session.intent(Intent.AcknowledgeNotice) }
            }
        }
    }
    SaveWarning(health, clock)
}

@Composable
internal fun SaveWarning(
    health: State<SaveHealth>,
    clock: WallClock,
) {
    val failure = health.value as? SaveHealth.FAILING ?: return
    val visible by produceState(false, failure, clock) {
        while (!failure.showWarning(clock.epochMs())) delay(WARNING_CHECK_MS)
        value = true
    }
    if (visible) {
        Box(Modifier.fillMaxSize().safeTop().padding(Studio.dimens.space8), contentAlignment = Alignment.TopCenter) {
            Toast(
                SAVE_WARNING,
                Modifier.clearAndSetSemantics {
                    text = AnnotatedString(SAVE_WARNING)
                    liveRegion = LiveRegionMode.Polite
                },
                compactText = "Can’t save",
            )
        }
    }
}

internal fun SessionState.faultCode(): String? {
    if (status != SessionStatus.FAULTED) return null
    return lastRejection?.code?.name?.removePrefix("ENGINE_") ?: "STORY"
}

private const val EMPTY_SIZE = 0
private const val WARNING_CHECK_MS = 1_000L
private const val SAVE_WARNING = "Progress isn’t saving"
private const val REST = 0f
