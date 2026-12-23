package studio.media.haptics

import java.util.Collections

internal enum class HapticPriority { ORDINARY, HEARTBEAT, RING }

internal data class HapticGate(
    val interactive: Boolean,
    val systemEnabled: Boolean,
    val enabled: Boolean,
    val light: Boolean,
) {
    val allowed: Boolean get() = interactive && systemEnabled && enabled
}

internal data class Pulse(
    val durationMs: Long,
    val amplitude: Int,
)

internal data class Primitive(
    val id: Int,
    val scale: Float,
    val delayMs: Int,
    val durationMs: Int? = null,
)

internal sealed interface Playback {
    data class Composition(
        val parts: List<Primitive>,
    ) : Playback

    data class Waveform(
        val pulses: List<Pulse>,
    ) : Playback
}

/** Hardware policy after the title pattern has been resolved. No Android effects are allocated for rejected requests. */
internal class HapticPlayer(
    private val capabilities: Capabilities,
    private val play: (Playback) -> Unit,
    private val cancel: () -> Unit,
) {
    private class Reservation(
        val priority: HapticPriority,
        val until: Long,
    ) {
        var started = false
    }

    private var active: Reservation? = null

    fun request(
        priority: HapticPriority,
        parts: List<Primitive>,
        fallback: List<Pulse>,
        gate: HapticGate,
        nowMs: Long,
    ): Boolean {
        if (!gate.allowed) {
            stop()
            return false
        }
        if (!capabilities.present || !valid(fallback)) return false
        val running = active?.takeIf { nowMs < it.until }
        if (running != null && running.priority >= priority) return false
        val effect = prepare(parts, fallback, gate.light)
        val next = Reservation(priority, deadline(nowMs, effect))
        return dispatch(effect, next, running?.started == true)
    }

    private fun dispatch(
        effect: Playback,
        next: Reservation,
        replace: Boolean,
    ): Boolean {
        active = next
        var sent = false
        try {
            if (replace) cancel()
            if (active !== next) return false
            next.started = true
            play(effect)
            sent = true
            return true
        } finally {
            if (!sent && active === next) active = null
        }
    }

    private fun deadline(
        start: Long,
        effect: Playback,
    ): Long =
        when (effect) {
            is Playback.Composition -> {
                effect.parts.fold(start) { time, part ->
                    addTime(time, part.delayMs.toLong() + duration(part))
                }
            }

            is Playback.Waveform -> {
                effect.pulses.fold(start) { time, pulse -> addTime(time, pulse.durationMs) }
            }
        }

    private fun addTime(
        start: Long,
        duration: Long,
    ): Long = if (start > Long.MAX_VALUE - duration) Long.MAX_VALUE else start + duration

    // Prefer measured durations. A calibrated spec may supply them on devices without duration queries.
    private fun duration(part: Primitive): Int = capabilities.durationsMs[part.id] ?: part.durationMs ?: OFF

    private fun valid(pulses: List<Pulse>): Boolean =
        pulses.any { it.amplitude > OFF } && pulses.all { it.durationMs > ZERO_MS && it.amplitude in OFF..MAX }

    private fun prepare(
        parts: List<Primitive>,
        fallback: List<Pulse>,
        light: Boolean,
    ): Playback {
        val scale = if (light) LIGHT else FULL
        return if (parts.isNotEmpty() && parts.all { supported(it) }) {
            val scaled = parts.map { it.copy(scale = it.scale * scale) }
            Playback.Composition(Collections.unmodifiableList(scaled))
        } else {
            val pulses = fallback.map { it.copy(amplitude = scaled(it.amplitude, scale)) }
            Playback.Waveform(Collections.unmodifiableList(pulses))
        }
    }

    fun stop() {
        val previous = active
        active = null
        if (previous?.started == true) cancel()
    }

    private fun supported(part: Primitive): Boolean =
        part.id in capabilities.supported && part.scale in ZERO..FULL && part.delayMs >= OFF && duration(part) > OFF

    private fun scaled(
        amplitude: Int,
        scale: Float,
    ): Int =
        when {
            amplitude == OFF -> OFF
            !capabilities.amplitudes -> DEFAULT
            else -> (amplitude * scale).toInt().coerceAtLeast(MIN)
        }

    private companion object {
        const val ZERO_MS = 0L
        const val OFF = 0
        const val MIN = 1
        const val MAX = 255
        const val DEFAULT = -1
        const val LIGHT = 0.5f
        const val FULL = 1f
        const val ZERO = 0f
    }
}
