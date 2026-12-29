package studio.media.audio

import kotlin.math.pow

enum class Bus { AMBIENT, TENSION, UI, CLIP }
const val UNITY = 1f
const val SILENT = 0f

// Fixture for P38.09's documented 12 dB speaking duck and 200 ms transition.
class FocusPolicy {
    private var speaking = false
    fun speaking(value: Boolean) {
        speaking = value
    }
    fun plan(bus: Bus): Plan {
        check(speaking && bus == Bus.AMBIENT)
        return Plan(10.0.pow(-12.0 / 20).toFloat(), 200)
    }
    data class Plan(val gain: Float, val rampMs: Int)
}
