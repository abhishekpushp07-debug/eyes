package studio.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.collections.immutable.PersistentList
import studio.kernel.TitleId
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Overlay
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.components.resetProgressDialog
import studio.ui.kit.icons.Icons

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
    val soundEnabled: Boolean = true,
    val lightHaptics: Boolean = false,
    val objects3d: Boolean = true,
    val hints: Boolean = true,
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
                SoundSettings(settings, onChange)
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
    Setting("Hints", "Point to the next step after a pause.", label(value.hints)) {
        change(value.copy(hints = !value.hints))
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
    Setting("3D objects", "Turn off to inspect objects in photos.", label(value.objects3d)) {
        change(value.copy(objects3d = !value.objects3d))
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

private const val NORMAL = 0
private const val LARGE = 1
private const val LARGEST = 2
private const val FULL = 1f
private const val LARGE_SCALE = 1.3f
private const val LARGEST_SCALE = 1.5f
