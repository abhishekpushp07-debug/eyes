package studio.app.debug

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import studio.app.BuildConfig
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.Primitive
import studio.ui.phone.notify.NotificationHaptics

private val patterns =
    linkedMapOf(
        "Tick" to Haptics.tick,
        "Soft" to Haptics.soft,
        "Long soft" to NotificationHaptics.longSoft,
        "Pair" to NotificationHaptics.pair,
        "Knock" to NotificationHaptics.knock,
        "Confirm" to Haptics.confirm,
        "Reject" to Haptics.reject,
        "Thud" to Haptics.thud,
        "Heartbeat" to Haptics.heartbeat,
        "Ring" to Haptics.ring,
    )

/** Disable the button's own tick while auditioning a pattern. This page exists only in debug. */
@Composable
internal fun HapticAudition(enabled: Boolean) {
    if (!BuildConfig.HAPTIC_AUDITION) return
    var expanded by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    val context = LocalContext.current
    CompositionLocalProvider(LocalHapticPlayer provides { _ -> }) {
        QuietButton("Vibration samples", { expanded = !expanded })
        if (expanded) {
            Column {
                Text(result.ifEmpty { "Hold the phone and play one sample at a time." })
                for ((name, pattern) in patterns) {
                    QuietButton(name, {
                        val path = if (enabled) play(context, pattern) else "Disabled in settings"
                        result = "$name · $path"
                    })
                }
            }
        }
    }
}

@Suppress("DEPRECATION") // The manager service is available only on Android 12 or later.
private fun motor(context: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        context.getSystemService(Vibrator::class.java)
    }

private fun play(
    context: Context,
    spec: HapticSpec,
): String {
    val audio = context.getSystemService(AudioManager::class.java)
    if (audio == null || audio.ringerMode == AudioManager.RINGER_MODE_SILENT) return "Silent mode"
    val motor = motor(context)?.takeIf { it.hasVibrator() } ?: return "No vibrator"
    val precise = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) compose(motor, spec) else null
    return try {
        motor.vibrate(precise ?: waveform(motor, spec))
        if (precise != null) "Primitives" else "Fallback"
    } catch (_: SecurityException) {
        "Vibration unavailable"
    }
}

@android.annotation.TargetApi(Build.VERSION_CODES.S)
private fun compose(
    motor: Vibrator,
    spec: HapticSpec,
): VibrationEffect? {
    val builder = VibrationEffect.startComposition()
    for (step in spec.primitives) {
        val id =
            when (step.primitive) {
                Primitive.Tick -> VibrationEffect.Composition.PRIMITIVE_TICK
                Primitive.Click -> VibrationEffect.Composition.PRIMITIVE_CLICK
                Primitive.Thud -> VibrationEffect.Composition.PRIMITIVE_THUD
                Primitive.QuickRise -> VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
                Primitive.QuickFall -> VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
            }
        if (!motor.areAllPrimitivesSupported(id)) return null
        builder.addPrimitive(id, step.scale, step.delayMs)
    }
    return builder.compose()
}

private fun waveform(
    motor: Vibrator,
    spec: HapticSpec,
): VibrationEffect {
    val power = spec.fallbackAmplitudes
    if (!motor.hasAmplitudeControl()) {
        for (index in power.indices) {
            if (power[index] != SILENCE) power[index] = VibrationEffect.DEFAULT_AMPLITUDE
        }
    }
    return VibrationEffect.createWaveform(spec.fallbackTimingsMs, power, NO_REPEAT)
}

private const val SILENCE = 0
private const val NO_REPEAT = -1
