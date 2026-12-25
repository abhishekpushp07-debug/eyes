package studio.render.fx.fault

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import studio.render.fx.Cost
import studio.render.fx.Effects
import studio.render.fx.Fx
import studio.render.fx.FxParams
import studio.ui.kit.effects.DeviceTier
import kotlin.math.cos
import kotlin.math.exp

internal object Shake : Fx {
    override val id = Effects.SHAKE
    override val minApi = LAYER_API
    override val minTier = DeviceTier.STANDARD
    override val cost = Cost.CHEAP

    override fun full(params: FxParams): Modifier = fallback(params)

    override fun fallback(params: FxParams): Modifier {
        if (params !is Fault || params.id != id) return Modifier
        return params.temporary { elapsed ->
            Modifier.graphicsLayer { translationX = density * spring(elapsed()) }
        }
    }

    fun spring(elapsed: Int): Float = LIMIT_DP * cos(elapsed * OMEGA) * exp(-elapsed / DECAY_MS)
}

private const val LIMIT_DP = 6f
private const val OMEGA = 0.067f
private const val DECAY_MS = 74f
private const val LAYER_API = 31
