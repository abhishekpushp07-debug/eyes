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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.CancellationException
import studio.apps.evidence.objectviewer.LocalObjectAllowance
import studio.apps.evidence.objectviewer.LocalObjects3dEnabled
import studio.render.fx.LocalFxAllowance
import studio.script.model.Lexicons
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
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
    PhoneFeedback(host) {
        WindowEffects(host) {
            VariantTools(host) {
                HostMotion {
                    Box(Modifier.fillMaxSize()) {
                        Box(if (phone) Modifier.clearAndSetSemantics { } else Modifier) {
                            if (soloTitle == null || !phone) Library(host, report)
                        }
                        if (phone) {
                            // The library stays composed for predictive back. Keep empty phone space inert.
                            Spacer(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures {} })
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
    val settings by host.graph.settings.state
        .collectAsState()
    val profile = pack?.manifest?.phone
    val lexicon = remember(pack) { pack?.let { Lexicons.layered(it.lexicon).value } ?: Lexicons.defaults }
    val wallpaper by produceState<LockWallpaper?>(null, host, pack?.manifest?.id) { value = loadWallpaper(host, pack) }
    StudioTheme(profile, profile?.dark ?: true, preferences.textScale, preferences.reduceMotion) {
        CompositionLocalProvider(
            LocalStudioLexicon provides lexicon,
            LocalObjects3dEnabled provides settings.objects3d,
            LocalObjectAllowance provides LocalFxAllowance.current,
        ) {
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = size.width * progress }) {
                PhoneEffects(host, { host.tension.level.floatValue }) {
                    val title = pack
                    if (route is RootState.InTitle && title != null && route.titleId == title.manifest.id) {
                        PlayPhone(host, route.session, title, wallpaper) {
                            host.exit { if (soloTitle != null) finish() }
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

private const val REST = 0f
