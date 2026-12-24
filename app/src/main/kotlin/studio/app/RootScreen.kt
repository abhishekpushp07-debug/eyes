package studio.app

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.CancellationException
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.script.model.Lexicons
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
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
    CompositionLocalProvider(LocalHapticPlayer provides haptics) {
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
                val leave = { host.exit { if (soloTitle != null) finish() } }
                SessionContent(active?.session, leave) {
                    if (active != null && title != null && active.titleId == title.manifest.id) {
                        val source = remember(active.session, title) { PhonePlayback(active.session, title) }
                        PlayPhone(host, source, { wallpaper }, leave)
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

/** Read only the two presentation signals. Ordinary director updates do not recompose the phone. */
@Composable
private fun SessionContent(
    session: TitleSession?,
    leave: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (session == null) {
        content()
        return
    }
    val state = session.state.collectAsState()
    val fault by remember(session) {
        derivedStateOf {
            val frame = state.value
            if (frame.status == SessionStatus.FAULTED) {
                frame.lastRejection
                    ?.code
                    ?.name
                    ?.removePrefix("ENGINE_") ?: "STORY"
            } else {
                null
            }
        }
    }
    val notice by remember(session) { derivedStateOf { state.value.notice } }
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
}

private const val REST = 0f
