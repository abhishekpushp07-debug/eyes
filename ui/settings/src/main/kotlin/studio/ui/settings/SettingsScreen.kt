package studio.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import kotlinx.collections.immutable.PersistentList
import studio.kernel.TitleId
import studio.ui.kit.Studio
import studio.ui.kit.a11y.action
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Overlay
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.components.rememberStableCallback
import studio.ui.kit.components.resetProgressDialog
import studio.ui.kit.icons.Icons
import studio.ui.kit.tokens.minimumTouchTarget
import kotlin.math.roundToInt

@Immutable
public data class ResetTarget(
    val id: TitleId,
    val name: String,
)

public enum class HubQuality { AUTO, LOW, HIGH }

@Immutable
@Suppress("LongParameterList")
public data class HubSettings(
    val fast: Boolean = false,
    val autoSend: Boolean = false,
    val haptics: Boolean = true,
    val interfaceVolume: Float = FULL,
    val voiceVolume: Float = FULL,
    val ambienceVolume: Float = FULL,
    val reduceMotion: Boolean = false,
    val textSizeStep: Int = NORMAL,
    val quality: HubQuality = HubQuality.AUTO,
) {
    public val textScale: Float
        get() =
            when (textSizeStep) {
                LARGE -> LARGE_SCALE
                LARGEST -> LARGEST_SCALE
                else -> FULL
            }
}

@Composable
public fun SettingsScreen(
    settings: HubSettings,
    titles: PersistentList<ResetTarget>,
    onChange: (HubSettings) -> Unit,
    onReset: (TitleId) -> Unit,
    onBack: () -> Unit,
) {
    var dialog by remember { mutableStateOf<Overlay?>(null) }
    val dismiss = { dialog = null }
    val d = Studio.dimens
    OverlayHost(dialog, dismiss, Modifier.background(Studio.colors.surface0)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(
                        max = d.maxContentWidth,
                    ).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(d.space16),
                verticalArrangement = Arrangement.spacedBy(d.space12),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pressable(onBack, description = "Back") { Icon(Icons.Back, null) }
                    Text("Settings", style = Studio.type.title)
                }
                ReadingSettings(settings, onChange)
                AudioSettings(settings, onChange)
                DisplaySettings(settings, onChange)
                if (titles.isNotEmpty()) {
                    Text("Reset all progress", style = Studio.type.header)
                    Text("Choose a story to erase its saved choices.", color = Studio.colors.onSurfaceMedium)
                    for (title in titles) {
                        QuietButton(title.name, {
                            dialog = resetProgressDialog(title.name, dismiss) { onReset(title.id) }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingSettings(
    value: HubSettings,
    change: (HubSettings) -> Unit,
) {
    val speed = if (value.fast) "Fast" else "Normal"
    Setting("Reading pace", "Change how quickly messages arrive.", speed) { change(value.copy(fast = !value.fast)) }
    Setting("Auto-send", "Send replies once typing finishes.", label(value.autoSend)) {
        change(value.copy(autoSend = !value.autoSend))
    }
    Setting("Haptics", "Feel taps and notifications.", label(value.haptics)) {
        change(value.copy(haptics = !value.haptics))
    }
}

@Composable
private fun AudioSettings(
    value: HubSettings,
    change: (HubSettings) -> Unit,
) {
    Text("Volume", style = Studio.type.header)
    Volume("Interface", "Taps, alerts and outgoing messages", value.interfaceVolume) {
        change(value.copy(interfaceVolume = it))
    }
    Volume("Voices", "Calls and recorded messages", value.voiceVolume) {
        change(value.copy(voiceVolume = it))
    }
    Volume("Background", "Sounds around the conversation", value.ambienceVolume) {
        change(value.copy(ambienceVolume = it))
    }
}

@Composable
private fun DisplaySettings(
    value: HubSettings,
    change: (HubSettings) -> Unit,
) {
    Text("Display", style = Studio.type.header)
    Setting("Reduce motion", "Use shorter, gentler transitions.", label(value.reduceMotion)) {
        change(value.copy(reduceMotion = !value.reduceMotion))
    }
    val size =
        when (value.textSizeStep) {
            LARGE -> "Large"
            LARGEST -> "Largest"
            else -> "Normal"
        }
    Setting("Text size", "Change how large messages appear.", size) {
        change(
            value.copy(
                textSizeStep =
                    if (value.textSizeStep in
                        NORMAL until LARGEST
                    ) {
                        value.textSizeStep.inc()
                    } else {
                        NORMAL
                    },
            ),
        )
    }
    val quality =
        value.quality.name
            .lowercase()
            .replaceFirstChar { it.uppercase() }
    Setting("Quality", "Choose the level of visual detail.", quality) {
        val choices = HubQuality.entries
        val next = choices[(choices.indexOf(value.quality).inc()) % choices.size]
        change(value.copy(quality = next))
    }
}

private fun label(enabled: Boolean): String = if (enabled) "On" else "Off"

@Composable
private fun Setting(
    name: String,
    explanation: String,
    value: String,
    onChange: () -> Unit,
) {
    Pressable(onChange, Modifier.fillMaxWidth()) {
        SettingLabel(name, explanation, value)
    }
}

@Composable
private fun SettingLabel(
    name: String,
    explanation: String,
    value: String,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space12),
    ) {
        Column(Modifier.weight(FULL)) {
            Text(name, style = Studio.type.label)
            Text(explanation, style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
        }
        Text(value, style = Studio.type.label, color = Studio.colors.accent)
    }
}

@Composable
private fun Volume(
    name: String,
    explanation: String,
    value: Float,
    update: (Float) -> Unit,
) {
    val colors = Studio.colors
    val d = Studio.dimens
    var width by remember { mutableFloatStateOf(FULL) }
    var drag by remember(value) { mutableFloatStateOf(value) }
    val assign =
        rememberStableCallback<Float> { raw ->
            drag = raw.coerceIn(EMPTY, FULL)
            update(drag)
        }
    val slider = rememberDraggableState { delta -> assign(drag + delta / width) }
    val muted = value == EMPTY
    SettingLabel(name, explanation, "${(value * PERCENT).roundToInt()}%")
    Box(
        Modifier
            .fillMaxWidth()
            .minimumTouchTarget()
            .onSizeChanged { width = it.width.toFloat().coerceAtLeast(FULL) }
            .semantics {
                contentDescription = name
                progressBarRangeInfo = ProgressBarRangeInfo(value, EMPTY..FULL)
                setProgress {
                    assign(it)
                    true
                }
            }.action(if (muted) "Full volume" else "Mute") { assign(if (muted) FULL else EMPTY) }
            .pointerInput(Unit) { detectTapGestures { assign(it.x / width) } }
            .draggable(slider, Orientation.Horizontal),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(d.space4).background(colors.surface3, Studio.shapes.pill))
        Box(Modifier.fillMaxWidth(value).height(d.space8).background(colors.accent, Studio.shapes.pill))
    }
}

private const val NORMAL = 0
private const val LARGE = 1
private const val LARGEST = 2
private const val EMPTY = 0f
private const val FULL = 1f
private const val LARGE_SCALE = 1.3f
private const val LARGEST_SCALE = 1.5f
private const val PERCENT = 100
