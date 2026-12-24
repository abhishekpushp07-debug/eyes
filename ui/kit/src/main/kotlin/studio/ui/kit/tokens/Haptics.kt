package studio.ui.kit.tokens

import androidx.compose.runtime.Immutable
import java.util.Collections

/** Platform vibration primitives are resolved by the media adapter when hardware supports them. */
public enum class Primitive { Tick, Click, Thud, QuickRise, QuickFall }

@Immutable
public data class Prim(
    val primitive: Primitive,
    val scale: Float,
    val delayMs: Int = 0,
) {
    init {
        require(scale in 0f..1f && delayMs >= 0)
    }
}

/** The array views passed to platform code cannot mutate a shared token. */
@Immutable
@ConsistentCopyVisibility
public data class HapticSpec private constructor(
    val primitives: List<Prim>,
    private val timings: List<Long>,
    private val amplitudes: List<Int>,
) {
    public constructor(
        primitives: List<Prim>,
        fallbackTimingsMs: LongArray,
        fallbackAmplitudes: IntArray,
    ) : this(
        Collections.unmodifiableList(primitives.toList()),
        fallbackTimingsMs.toList(),
        fallbackAmplitudes.toList(),
    )

    init {
        require(primitives.isNotEmpty() && timings.isNotEmpty())
        require(timings.size == amplitudes.size)
        require(timings.all { it >= 0L } && timings.any { it > 0L })
        require(amplitudes.all { it in 0..255 })
    }

    public val fallbackTimingsMs: LongArray get() = timings.toLongArray()
    public val fallbackAmplitudes: IntArray get() = amplitudes.toIntArray()
}

public object Haptics {
    public val tick: HapticSpec = pulse(Prim(Primitive.Tick, 0.55f), 12, 74)
    public val soft: HapticSpec = pulse(Prim(Primitive.Click, 0.30f), 18, 48)
    public val confirm: HapticSpec = pulse(Prim(Primitive.Click, 0.72f), 28, 145)
    public val reject: HapticSpec =
        HapticSpec(
            listOf(Prim(Primitive.Tick, 0.95f), Prim(Primitive.Tick, 0.78f, 14)),
            longArrayOf(16, 14, 16),
            intArrayOf(170, 0, 150),
        )
    public val thud: HapticSpec = pulse(Prim(Primitive.Thud, 0.88f), 80, 205)
    public val heartbeat: HapticSpec =
        HapticSpec(
            listOf(Prim(Primitive.Click, 0.65f), Prim(Primitive.Click, 0.42f, 105)),
            longArrayOf(35, 105, 28),
            intArrayOf(150, 0, 105),
        )
    public val ring: HapticSpec =
        HapticSpec(
            listOf(
                Prim(Primitive.QuickRise, 0.9f),
                Prim(Primitive.QuickFall, 0.75f),
                Prim(Primitive.QuickRise, 0.9f, 130),
                Prim(Primitive.QuickFall, 0.75f),
            ),
            longArrayOf(70, 80, 130, 70, 80),
            intArrayOf(150, 205, 0, 150, 205),
        )

    private fun pulse(
        primitive: Prim,
        ms: Long,
        amplitude: Int,
    ): HapticSpec = HapticSpec(listOf(primitive), longArrayOf(ms), intArrayOf(amplitude))
}
