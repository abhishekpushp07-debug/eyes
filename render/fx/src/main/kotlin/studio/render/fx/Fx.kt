package studio.render.fx

import androidx.compose.ui.Modifier
import studio.ui.kit.effects.DeviceTier

public enum class Cost { FREE, CHEAP, HEAVY }

public interface FxParams

public interface Fx {
    public val id: String
    public val minApi: Int
    public val minTier: DeviceTier
    public val cost: Cost

    public fun full(params: FxParams): Modifier

    public fun fallback(params: FxParams): Modifier
}

public object Effects {
    public const val GRADE: String = "fx.grade"
    public const val DEPTH: String = "fx.depth"
    public const val GLITCH: String = "fx.glitch"
    public const val SHAKE: String = "fx.shake"
    public const val RELIEF: String = "fx.relief"
}

internal const val SHADER_API = 33

internal enum class Form { NONE, FALLBACK, FULL }

internal data class Conditions(
    val api: Int,
    val tier: DeviceTier,
    val allowance: Int,
    val reduceMotion: Boolean,
)
