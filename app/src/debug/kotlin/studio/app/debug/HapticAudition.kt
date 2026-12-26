package studio.app.debug

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.flow.StateFlow
import studio.app.BuildConfig
import studio.app.PhonePreferences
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

@Composable
internal fun HapticAudition(preferences: StateFlow<PhonePreferences>) {
    if (!BuildConfig.HAPTIC_AUDITION) return
    val settings by preferences.collectAsState()
    HapticSamples(settings.haptics)
}

/** Disable the button's own tick while auditioning a pattern. This page exists only in debug. */
@Composable
internal fun HapticSamples(enabled: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    CompositionLocalProvider(LocalHapticPlayer provides { _ -> }) {
        QuietButton("Vibration samples", { expanded = !expanded })
        if (expanded) {
            val sample = rememberSample(enabled)
            key(sample) {
                Column {
                    Text(result.ifEmpty { "Hold the phone and play one sample at a time." })
                    for ((name, pattern) in patterns) {
                        QuietButton(name, {
                            if (expanded) sample?.invoke(pattern)?.let { result = "$name · $it" }
                        })
                    }
                }
            }
        }
    }
}

/** A tap belongs to one expanded, resumed session, even if an old action is retained. */
@Composable
private fun rememberSample(enabled: Boolean): ((HapticSpec) -> String?)? {
    val context = LocalContext.current
    var sample by remember { mutableStateOf<((HapticSpec) -> String?)?>(null) }
    LifecycleResumeEffect(context, enabled) {
        var current = true
        var cancelSample: (() -> Unit)? = null
        sample = { pattern ->
            when {
                !current -> null
                !enabled -> "Disabled in settings"
                else -> play(context, pattern) { cancelSample = it }
            }
        }
        onPauseOrDispose {
            current = false
            sample = null
            try {
                cancelSample?.invoke()
            } catch (_: SecurityException) {
                // Permission can be lost after playback starts.
            }
        }
    }
    return sample
}

@Suppress("DEPRECATION") // The manager service is available only on Android 12 or later.
private fun motor(context: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        context.getSystemService(Vibrator::class.java)
    }

private class Sample(
    val effect: VibrationEffect,
    val durationMs: Long,
)

private fun play(
    context: Context,
    spec: HapticSpec,
    started: (cancel: () -> Unit) -> Unit,
): String {
    return try {
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio == null || audio.ringerMode == AudioManager.RINGER_MODE_SILENT) return "Silent mode"
        val motor = motor(context)?.takeIf { it.hasVibrator() } ?: return "No vibrator"
        val precise = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) compose(motor, spec) else null
        val sample = precise ?: waveform(motor, spec)
        val endMs = SystemClock.uptimeMillis() + sample.durationMs
        motor.vibrate(sample.effect)
        started {
            // Vibrator.cancel() would also stop a later vibration from this app.
            if (SystemClock.uptimeMillis() < endMs) motor.cancel()
        }
        if (precise != null) "Primitives" else "Fallback"
    } catch (_: SecurityException) {
        "Vibration unavailable"
    }
}

@android.annotation.TargetApi(Build.VERSION_CODES.S)
private fun compose(
    motor: Vibrator,
    spec: HapticSpec,
): Sample? {
    val builder = VibrationEffect.startComposition()
    var durationMs = NO_DURATION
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
        val primitiveMs = motor.getPrimitiveDurations(id).singleOrNull()?.toLong() ?: return null
        if (primitiveMs <= NO_DURATION) return null
        durationMs += primitiveMs + step.delayMs
        builder.addPrimitive(id, step.scale, step.delayMs)
    }
    return Sample(builder.compose(), durationMs)
}

private fun waveform(
    motor: Vibrator,
    spec: HapticSpec,
): Sample {
    val power = spec.fallbackAmplitudes
    if (!motor.hasAmplitudeControl()) {
        for (index in power.indices) {
            if (power[index] != SILENCE) power[index] = VibrationEffect.DEFAULT_AMPLITUDE
        }
    }
    val timings = spec.fallbackTimingsMs
    return Sample(VibrationEffect.createWaveform(timings, power, NO_REPEAT), timings.sum())
}

private const val NO_DURATION = 0L
private const val SILENCE = 0
private const val NO_REPEAT = -1
