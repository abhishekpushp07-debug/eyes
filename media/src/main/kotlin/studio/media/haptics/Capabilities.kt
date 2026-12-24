package studio.media.haptics

import android.os.Build
import android.os.Vibrator

internal data class Capabilities(
    val present: Boolean,
    val amplitudes: Boolean,
    val supported: Set<Int>,
    val durationsMs: Map<Int, Int> = emptyMap(),
) {
    companion object {
        private const val NONE = 0

        fun probe(
            vibrator: Vibrator?,
            primitives: Set<Int>,
        ): Capabilities {
            if (vibrator == null || !vibrator.hasVibrator()) return Capabilities(false, false, emptySet())
            val ids = primitives.toIntArray()
            val supported =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && ids.isNotEmpty()) {
                    val available = vibrator.arePrimitivesSupported(*ids)
                    ids.filterIndexed { index, _ -> available[index] }.toSet()
                } else {
                    emptySet()
                }
            val durations =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supported.isNotEmpty()) {
                    val times = vibrator.getPrimitiveDurations(*ids)
                    ids.indices.filter { ids[it] in supported && times[it] > NONE }.associate { ids[it] to times[it] }
                } else {
                    emptyMap()
                }
            return Capabilities(true, vibrator.hasAmplitudeControl(), supported, durations)
        }
    }
}
