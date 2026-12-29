package studio.media.audio

import kotlin.math.nextDown

/** Sample at first display or dispatch. Pass captionVolume to the sound caption policy. */
public class SilentPlay(mediaVolume: Int, soundEnabled: Boolean) {
    public val captionVolume: Int = if (soundEnabled && mediaVolume > 0) mediaVolume else 0
    public val audible: Boolean = captionVolume > 0

    public class Profile internal constructor(public val durationMs: Int) {
        /** Line-relative caption position from the pause-aware player clock. */
        public fun positionMs(elapsedMs: Long): Int = elapsedMs.coerceIn(0L, durationMs.toLong()).toInt()

        public fun fraction(elapsedMs: Long): Float {
            val position = positionMs(elapsedMs)
            if (position == durationMs) return 1f
            // Float rounding must not signal completion before the last millisecond.
            return (position.toDouble() / durationMs).toFloat().coerceAtMost(1f.nextDown())
        }
    }

    /** Null means an accepted voice request owns timing. A refused or absent voice uses profile time. */
    public fun line(profileMs: Int, startVoice: () -> Boolean): Profile? {
        if (audible && startVoice()) return null
        return Profile(profileMs.coerceAtLeast(1))
    }

    /** Supply a vibration only for an arrival with a matching haptic. */
    public fun cue(hapticsAllowed: Boolean, play: () -> Unit, arrivalHaptic: (() -> Unit)? = null) {
        if (audible) play() else if (hapticsAllowed) arrivalHaptic?.invoke()
    }

    /** Keep the same authored value on the visual path even when the audio layer is unavailable. */
    public fun <T> tension(value: T, visual: (T) -> Unit, layer: (T) -> Unit) {
        visual(value)
        if (audible) layer(value)
    }

    /** The save owner claims the hint atomically. Missing lexicon copy must not consume the claim. */
    public fun noteOpened(transcriptBelow: String?, claimForSave: () -> Boolean): String? {
        if (audible || transcriptBelow.isNullOrBlank()) return null
        if (transcriptBelow.any { it.isISOControl() || it == '\u2028' || it == '\u2029' }) return null
        return if (claimForSave()) transcriptBelow else null
    }
}
