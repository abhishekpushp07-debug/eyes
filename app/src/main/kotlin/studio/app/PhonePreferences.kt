package studio.app

import androidx.compose.runtime.Immutable
import studio.platform.DeviceInfo
import studio.platform.Quality
import studio.platform.Settings
import studio.ui.kit.effects.DeviceTier
import studio.ui.settings.HubSettings
import studio.platform.device.DeviceTier as HardwareTier

@Immutable
internal data class PhonePreferences(
    private val settings: HubSettings = HubSettings(),
    val reduceMotion: Boolean = false,
    val tier: DeviceTier = DeviceTier.LOW,
) {
    val fast: Boolean get() = settings.fast
    val autoSend: Boolean get() = settings.autoSend
    val haptics: Boolean get() = settings.haptics
    val hints: Boolean get() = settings.hints
    val textScale: Float get() = settings.textScale
}

internal fun Settings.phone(
    device: DeviceInfo?,
    policy: RenderPolicy,
    systemReducedMotion: Boolean?,
): PhonePreferences =
    PhonePreferences(
        toHubSettings(),
        reduceMotion || systemReducedMotion == true || !policy.effectsEnabled,
        quality.renderTier(device?.tier ?: HardwareTier.FLOOR, policy),
    )

internal fun Quality.renderTier(
    hardware: HardwareTier,
    policy: RenderPolicy,
): DeviceTier =
    when {
        policy.lowQuality || this == Quality.LOW -> DeviceTier.LOW
        this == Quality.HIGH -> DeviceTier.HIGH
        hardware == HardwareTier.REFERENCE -> DeviceTier.HIGH
        hardware == HardwareTier.MID -> DeviceTier.STANDARD
        else -> DeviceTier.LOW
    }
