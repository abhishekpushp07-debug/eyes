package studio.media.haptics

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.lifecycle.Lifecycle
import studio.media.tension.Band

/** A platform-neutral pattern assembled by the UI from its immutable token. */
public class Pattern(
    primitives: List<Part>,
    timings: LongArray,
    amplitudes: IntArray,
) {
    public data class Part(
        val name: String,
        val scale: Float,
        val delayMs: Int,
    )

    internal val parts =
        primitives
            .mapNotNull { part ->
                val id = primitiveIds[part.name] ?: return@mapNotNull null
                Primitive(id, part.scale, part.delayMs)
            }.takeIf { it.size == primitives.size }
            .orEmpty()
    internal val pulses =
        timings.indices.filter { timings[it] > NO_DURATION }.map {
            Pulse(
                timings[it],
                amplitudes[it],
            )
        }
}

private val primitiveIds =
    mapOf(
        "Click" to Composition.PRIMITIVE_CLICK,
        "Tick" to Composition.PRIMITIVE_TICK,
        "Thud" to Composition.PRIMITIVE_THUD,
        "QuickRise" to Composition.PRIMITIVE_QUICK_RISE,
        "QuickFall" to Composition.PRIMITIVE_QUICK_FALL,
    )

/** An absent actuator is valid. Only an active title may schedule a heartbeat. */
public class DeviceHaptics(
    context: Context,
    beat: Pattern,
) : AutoCloseable {
    private val app = context.applicationContext
    private val power = app.getSystemService(PowerManager::class.java)

    @Suppress("DEPRECATION")
    private val vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            app.getSystemService(Vibrator::class.java)
        }
    private val capabilities = Capabilities.probe(vibrator, primitiveIds.values.toSet())
    private val actuator =
        TouchOutput(
            app.checkSelfPermission(Manifest.permission.VIBRATE) == PackageManager.PERMISSION_GRANTED,
            ::vibrate,
            { vibrator?.cancel() },
            { (context as? Activity)?.window?.decorView?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) },
        )
    private val player = HapticPlayer(capabilities, actuator::play, actuator::stop)
    private var enabled = false
    private var light = false
    private var active = false
    private var touching = false
    private var busyUntil = NO_DURATION
    private val heartbeat = Heartbeat({ send(beat, HapticPriority.HEARTBEAT) }, player::stop)

    private var owner: HapticLifecycle? = null

    /** Bind only after the title is mounted. A paused activity overrides stale foreground settings. */
    public fun bind(lifecycle: Lifecycle) {
        owner?.close()
        val output =
            HapticRequest { priority, parts, pulses, on, lightTouch ->
                val gate = HapticGate(power?.isInteractive == true, systemFeedback(), on, lightTouch)
                player.request(priority, parts, pulses, gate, SystemClock.elapsedRealtime())
            }
        owner = HapticLifecycle(lifecycle, output, ::silence) { active = false }
    }

    private fun silence() {
        heartbeat.silence()
        player.stop()
        busyUntil = NO_DURATION
        touching = false
    }

    override fun close() {
        owner?.close()
        owner = null
    }

    public fun configure(
        foreground: Boolean,
        on: Boolean,
        lightTouch: Boolean,
    ) {
        active = foreground
        enabled = on
        light = lightTouch
        if (!enabled || !active) silence()
    }

    public fun touch(pressed: Boolean) {
        touching = pressed
        if (pressed) heartbeat.silence()
    }

    public fun play(
        pattern: Pattern,
        ring: Boolean = false,
    ) {
        heartbeat.silence()
        val sent = send(pattern, if (ring) HapticPriority.RING else HapticPriority.ORDINARY)
        if (sent) busyUntil = SystemClock.elapsedRealtime() + pattern.pulses.sumOf { it.durationMs }
    }

    public fun pulse(
        band: Band,
        level: Float,
    ) {
        val now = SystemClock.elapsedRealtime()
        val current = if (active && enabled && capabilities.present) band else Band.CALM
        heartbeat.tick(now, current, level, touching, now < busyUntil)
    }

    private fun send(
        pattern: Pattern,
        priority: HapticPriority,
    ): Boolean {
        if (!active || !enabled || !capabilities.present) return false
        val channel = owner?.active ?: return false
        return channel.request(priority, pattern.parts, pattern.pulses, enabled, light)
    }

    @Suppress("DEPRECATION") // Before Android 13 touch vibration has no public usage-specific gate.
    private fun systemFeedback(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return true
        return Settings.System.getInt(app.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, DISABLED) !=
            DISABLED
    }

    private fun vibrate(playback: Playback) {
        val effect =
            when (playback) {
                is Playback.Waveform -> {
                    VibrationEffect.createWaveform(
                        playback.pulses.map { it.durationMs }.toLongArray(),
                        playback.pulses.map { it.amplitude }.toIntArray(),
                        NO_REPEAT,
                    )
                }

                is Playback.Composition -> {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
                    val sequence = VibrationEffect.startComposition()
                    for (part in playback.parts) sequence.addPrimitive(part.id, part.scale, part.delayMs)
                    sequence.compose()
                }
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val touch = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
            vibrator?.vibrate(effect, touch)
        } else {
            vibrator?.vibrate(effect)
        }
    }
}

/** The ordinary system touch path needs no vibration permission and respects the device setting. */
internal class TouchOutput(
    private val permitted: Boolean,
    private val vibrate: (Playback) -> Unit,
    private val cancel: () -> Unit,
    private val systemTouch: () -> Unit,
) {
    fun play(effect: Playback) {
        if (permitted) vibrate(effect) else systemTouch()
    }

    fun stop() {
        if (permitted) cancel()
    }
}

private const val NO_DURATION = 0L
private const val DISABLED = 0
private const val NO_REPEAT = -1
