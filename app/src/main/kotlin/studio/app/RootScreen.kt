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
import studio.engine.session.Intent
import studio.engine.session.SaveHealth
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.WallClock
import studio.script.model.Lexicons
import studio.ui.kit.LocalOpenSettings
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.Toast
import studio.ui.kit.effects.LocalDeviceTier
import studio.ui.kit.layout.safeBottom
import studio.ui.kit.layout.safeTop
import studio.ui.kit.tokens.HapticSpec

@Composable
internal fun RootScreen(
    host: RootHost,
    link: TitleLink?,
    report: () -> Unit,
    finish: () -> Unit,
) {
    DeferredStartup { host.start(link) }
    val route by host.state.collectAsState()
    val settings by host.settingsVisible.collectAsState()
    val preferences by host.preferences.collectAsState()
    val phone = route !is RootState.Hub && !settings
    val haptics: ((HapticSpec) -> Unit)? = if (preferences.haptics) null else { _ -> }
    CompositionLocalProvider(LocalHapticPlayer provides haptics, LocalDeviceTier provides preferences.tier) {
        VariantTools(host) {
            HostMotion {
                Box(Modifier.fillMaxSize()) {
                    Box(if (phone) Modifier.clearAndSetSemantics { } else Modifier) {
                        if (soloTitle == null || !phone) Library(host, report)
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
    if (soloTitle != null && route is RootState.InTitle) {
        LaunchedEffect(host) {
            withFrameNanos { }
            report()
        }
    }
}

@Composable
private fun TitleLayer(
    host: RootHost,
    route: RootState,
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
    val pack by host.title.collectAsState()
    val profile = pack?.manifest?.phone
    val lexicon = remember(pack) { pack?.let { Lexicons.layered(it.lexicon).value } ?: Lexicons.defaults }
    val window = LocalWindowInfo.current.containerSize
    // A resize may keep displaying the last decode. A title switch must clear it immediately.
    val wallpaper by key(host, pack?.manifest?.id, profile?.wallpaper) {
        produceState<ImageBitmap?>(null, window) { value = loadWallpaper(host, pack, window) }
    }
    StudioTheme(profile, profile?.dark ?: true, preferences.textScale, preferences.reduceMotion) {
        CompositionLocalProvider(LocalStudioLexicon provides lexicon) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = size.width * progress }) {
                val active = route as? RootState.InTitle
                val title = pack
                val leave = { host.leaveTitle(finish) }
                SessionContent(active?.session, host.graph.clock, leave) {
                    if (active != null && title != null && active.titleId == title.manifest.id) {
                        val source = remember(active.session, title) { PhonePlayback(active.session, title) }
                        val openSettings = remember(host) { { host.settingsVisible.value = true } }
                        CompositionLocalProvider(LocalOpenSettings provides openSettings) {
                            PlayPhone(host, source, { wallpaper }, leave)
                        }
                    } else {
                        PhonePreview(title?.manifest?.name.orEmpty(), true, { wallpaper }) {
                            host.settingsVisible.value = true
                        }
                    }
                }
            }
        }
    }
}

/** Ordinary director updates do not recompose the phone. */
@Composable
private fun SessionContent(
    session: TitleSession?,
    clock: WallClock,
    leave: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (session == null) {
        content()
        return
    }
    val state = session.state.collectAsState()
    val fault by remember(state) { derivedStateOf { state.value.faultCode() } }
    val notice by remember(state) { derivedStateOf { state.value.notice } }
    val health = remember(state) { derivedStateOf { state.value.saveHealth } }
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

private const val WARNING_CHECK_MS = 1_000L
private const val SAVE_WARNING = "Progress isn’t saving"
private const val REST = 0f
