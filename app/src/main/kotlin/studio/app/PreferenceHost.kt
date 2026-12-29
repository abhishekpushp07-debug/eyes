package studio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.platform.Quality
import studio.platform.Settings
import studio.platform.SettingsStore
import studio.ui.kit.components.Toast
import studio.ui.kit.tokens.Sounds
import studio.ui.settings.HubQuality
import studio.ui.settings.HubSettings
import studio.ui.settings.LocalSoundPreview
import studio.ui.settings.SoundChannel
import kotlin.coroutines.coroutineContext

internal fun Settings.toHubSettings(): HubSettings =
    HubSettings(
        fast = pace == Pace.FAST,
        autoSend = autoSend,
        haptics = haptics,
        soundEnabled = soundEnabled,
        lightHaptics = lightHaptics,
        objects3d = objects3d,
        interfaceVolume = interfaceVolume,
        voiceVolume = voiceVolume,
        ambienceVolume = ambienceVolume,
        reduceMotion = reduceMotion,
        textSizeStep = textSizeStep,
        quality = HubQuality.valueOf(quality.name),
    )

internal suspend fun SettingsStore.writeHubSettings(settings: HubSettings): Boolean =
    update { current ->
        current.copy(
            pace = if (settings.fast) Pace.FAST else Pace.NORMAL,
            autoSend = settings.autoSend,
            haptics = settings.haptics,
            soundEnabled = settings.soundEnabled,
            lightHaptics = settings.lightHaptics,
            objects3d = settings.objects3d,
            interfaceVolume = settings.interfaceVolume,
            voiceVolume = settings.voiceVolume,
            ambienceVolume = settings.ambienceVolume,
            reduceMotion = settings.reduceMotion,
            textSizeStep = settings.textSizeStep,
            quality = Quality.valueOf(settings.quality.name),
        )
    }

@Composable
internal fun PreferenceHost(
    host: RootHost,
    content: @Composable (HubSettings, (HubSettings) -> Unit) -> Unit,
) {
    val editor = host.editor
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        PreviewSound(host) { content(editor.local, editor::change) }
        if (editor.failed) Toast("Settings couldn’t be saved. Try again.", compactText = "Settings not saved")
    }
}

@Composable
private fun PreviewSound(
    host: RootHost,
    content: @Composable () -> Unit,
) {
    val sample: (SoundChannel, Float) -> Unit = { channel, volume ->
        val cue =
            when (channel) {
                SoundChannel.INTERFACE -> Sounds.send
                SoundChannel.VOICES -> Sounds.receive
                SoundChannel.ATMOSPHERE -> Sounds.card
            }
        host.sample(cue, volume)
    }
    CompositionLocalProvider(LocalSoundPreview provides sample, content = content)
}

/** Leaving settings must not cancel the final write, even in solo where the shelf is absent. */
@Stable
internal class SettingsEditor(
    private val host: RootHost,
) {
    private val store = host.graph.settings
    private val writes = Channel<HubSettings>(Channel.CONFLATED)
    var local by mutableStateOf(store.state.value.toHubSettings())
        private set
    var failed by mutableStateOf(false)
        private set

    init {
        host.scope.launch {
            for (next in writes) {
                val saved = store.writeHubSettings(next)
                if (local != next) continue
                failed = !saved
                if (!saved) {
                    local = store.state.value.toHubSettings()
                    host.applySessionSettings(next, local)
                }
            }
        }
    }

    fun change(next: HubSettings) {
        host.applySessionSettings(local, next)
        local = next
        writes.trySend(next)
    }
}

internal fun RootHost.applySessionSettings(
    previous: HubSettings,
    settings: HubSettings,
) {
    (state.value as? RootState.InTitle)?.session?.applyReadingSettings(previous, settings)
}

internal fun TitleSession.applyReadingSettings(
    previous: HubSettings,
    settings: HubSettings,
) {
    if (settings.autoSend != previous.autoSend) setAutoSend(settings.autoSend)
    if (settings.fast != previous.fast) intent(Intent.SetPace(if (settings.fast) Pace.FAST else Pace.NORMAL))
}

/** The window recomposer already observes Android's animation scale. */
internal suspend fun RootHost.observeMotionScale() {
    val scale = coroutineContext[MotionDurationScale] ?: return
    // The first read initializes Compose state, before snapshotFlow enters a read-only snapshot.
    applyMotionScale(scale.scaleFactor <= STOPPED)
    snapshotFlow { scale.scaleFactor <= STOPPED }.collect { applyMotionScale(it) }
}

private fun RootHost.applyMotionScale(reduced: Boolean) {
    if (systemReducedMotion == reduced) return
    systemReducedMotion = reduced
    if (startup.value != null) refreshPreferences()
}

internal fun RootHost.refreshPreferences(settings: Settings = graph.settings.state.value) {
    preferences.value = settings.phone(graph.device, graph.recovery.rendering, systemReducedMotion)
}

private const val STOPPED = 0f
