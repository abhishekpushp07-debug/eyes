package studio.ui.hub.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import studio.ui.hub.HubSettings
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.minimumTouchTarget
import kotlin.math.roundToInt

public enum class SoundChannel { INTERFACE, VOICES, ATMOSPHERE }

public val LocalSoundPreview: androidx.compose.runtime.ProvidableCompositionLocal<(SoundChannel, Float) -> Unit> =
    staticCompositionLocalOf { { _, _ -> } }

internal fun HubSettings.changedVolume(
    channel: SoundChannel,
    gain: Float,
): HubSettings {
    val value = gain.coerceIn(MUTED, FULL)
    return when (channel) {
        SoundChannel.INTERFACE -> copy(interfaceVolume = value)
        SoundChannel.VOICES -> copy(voiceVolume = value)
        SoundChannel.ATMOSPHERE -> copy(ambienceVolume = value)
    }
}

internal fun HubSettings.gainsSince(
    before: HubSettings,
    setBusGain: (SoundChannel, Float) -> Unit,
) {
    fun set(
        bus: SoundChannel,
        old: Float,
        current: Float,
    ) {
        val previous = if (before.soundEnabled) old else MUTED
        val next = if (soundEnabled) current else MUTED
        if (next != previous) setBusGain(bus, next)
    }
    set(SoundChannel.INTERFACE, before.interfaceVolume, interfaceVolume)
    set(SoundChannel.VOICES, before.voiceVolume, voiceVolume)
    set(SoundChannel.ATMOSPHERE, before.ambienceVolume, ambienceVolume)
}

@Composable
public fun SoundSettings(
    value: HubSettings,
    change: (HubSettings) -> Unit,
) {
    val preview = LocalSoundPreview.current
    Column(verticalArrangement = Arrangement.spacedBy(Studio.dimens.space12)) {
        Text("Sound and vibration", style = Studio.type.header)
        Toggle(
            "Game sound",
            if (value.soundEnabled) "On" else "Off",
        ) { change(value.copy(soundEnabled = !value.soundEnabled)) }
        SoundChannel.entries.forEach { channel ->
            val (name, gain) =
                when (channel) {
                    SoundChannel.INTERFACE -> "Interface" to value.interfaceVolume
                    SoundChannel.VOICES -> "Voices" to value.voiceVolume
                    SoundChannel.ATMOSPHERE -> "Atmosphere" to value.ambienceVolume
                }
            Slider(name, gain, { change(value.changedVolume(channel, it)) }) {
                if (value.soundEnabled) preview(channel, it)
            }
        }
        Toggle("Vibration", if (value.haptics) "On" else "Off") { change(value.copy(haptics = !value.haptics)) }
        if (value.haptics) {
            Toggle("Intensity", if (value.lightHaptics) "Light" else "Full") {
                change(value.copy(lightHaptics = !value.lightHaptics))
            }
        }
        Text(
            "Play in silence. With sound off, voice notes show a transcript. Important cues also appear on screen or through vibration.",
            style = Studio.type.bodySmall,
            color = Studio.colors.onSurfaceMedium,
        )
    }
}

@Composable
private fun Toggle(
    name: String,
    label: String,
    action: () -> Unit,
) {
    Pressable(action, Modifier.fillMaxWidth()) { Label(name, label) }
}

@Composable
private fun Label(
    name: String,
    value: String,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(name, Modifier.weight(FULL), style = Studio.type.label)
        Text(value, style = Studio.type.label, color = Studio.colors.accent)
    }
}

@Composable
private fun Slider(
    name: String,
    value: Float,
    update: (Float) -> Unit,
    sample: (Float) -> Unit,
) {
    val latest by rememberUpdatedState(update)
    val preview by rememberUpdatedState(sample)
    var width by remember { mutableFloatStateOf(FULL) }
    var position by remember(value) { mutableFloatStateOf(value) }
    val assign by rememberUpdatedState<(Float) -> Unit> { raw ->
        position = raw.coerceIn(MUTED, FULL)
    }
    val commit by rememberUpdatedState<() -> Unit> {
        latest(position)
        preview(position)
    }
    val drag = rememberDraggableState { delta -> assign(position + delta / width) }
    Label(name, "${(position * PERCENT).roundToInt()}%")
    Box(
        Modifier
            .fillMaxWidth()
            .minimumTouchTarget()
            .onSizeChanged { width = it.width.toFloat().coerceAtLeast(FULL) }
            .semantics {
                contentDescription = name
                progressBarRangeInfo = ProgressBarRangeInfo(position, MUTED..FULL)
                setProgress {
                    assign(it)
                    commit()
                    true
                }
            }.pointerInput(Unit) {
                detectTapGestures {
                    assign(it.x / width)
                    commit()
                }
            }.draggable(drag, Orientation.Horizontal, onDragStopped = { commit() }),
        contentAlignment = Alignment.CenterStart,
    ) {
        val shape = Studio.shapes.pill
        Box(Modifier.fillMaxWidth().height(Studio.dimens.space4).background(Studio.colors.surface3, shape))
        Box(Modifier.fillMaxWidth(position).height(Studio.dimens.space8).background(Studio.colors.accent, shape))
    }
}

private const val PERCENT = 100

private const val MUTED = 0f
private const val FULL = 1f
