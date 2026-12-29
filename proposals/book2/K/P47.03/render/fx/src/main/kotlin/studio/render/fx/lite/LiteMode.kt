package studio.render.fx.lite

import studio.render.fx.governor.Allowance

/** One serialized owner. A true return means the host actually created one admitted layer. */
internal class LiteMode(
    private val currentAllowance: () -> Allowance,
    private val createLayer: (Layer) -> Boolean,
) {
    enum class Layer { Blur, Depth, Grain, ThreeD }
    enum class Photo { Flat, WithDepth }
    enum class ObjectView { Still, Model }
    enum class Vignette { PlainGradient, Standard }

    sealed interface Glass {
        data class Solid(val themeSurface: Int) : Glass
        data object Frosted : Glass
    }

    data class DecodeSize(val width: Int, val height: Int) {
        init {
            require(width > 0 && height > 0)
        }
    }

    data class Transition(val durationMillis: Long, val blur: Boolean)

    private val created = LongArray(Layer.entries.size)
    private var active: Screen? = null

    fun count(layer: Layer): Long = created[layer.ordinal]

    /** Sample the effective tier, player preference and startup override only on navigation. */
    fun enterScreen(effectiveTierIsLite: Boolean, lighterGraphics: Boolean, sessionOverride: Boolean): Screen =
        Screen(effectiveTierIsLite || lighterGraphics || sessionOverride).also { active = it }

    inner class Screen internal constructor(val isLite: Boolean) {
        // An outgoing composition can still draw after its successor has entered.
        private val allowance: Allowance
            get() = if (isLite || active !== this) Allowance(0) else currentAllowance()

        private fun allocate(layer: Layer): Boolean {
            val allowed = when (layer) {
                Layer.Blur -> allowance.blur
                Layer.Depth -> allowance.depth
                Layer.Grain -> allowance.grain
                Layer.ThreeD -> allowance.idle3d
            }
            if (!allowed || !createLayer(layer)) return false
            created[layer.ordinal]++
            return true
        }

        fun glass(themeSurface: Int): Glass =
            if (allocate(Layer.Blur)) Glass.Frosted else Glass.Solid(themeSurface)

        fun photo(): Photo = if (allocate(Layer.Depth)) Photo.WithDepth else Photo.Flat

        fun grain(): Boolean = allocate(Layer.Grain)

        val vignette: Vignette
            get() = if (allowance.shader) Vignette.Standard else Vignette.PlainGradient

        /** Call once per viewer open, after policy, thermal and memory admission. */
        fun openObject(liveAllowed: Boolean): ObjectView =
            if (liveAllowed && allocate(Layer.ThreeD)) ObjectView.Model else ObjectView.Still

        /** Apply both ceilings to the same unscaled target, before slot and cache admission. */
        fun backdrop(source: DecodeSize, governorPercent: Int): DecodeSize {
            require(governorPercent in 1..100)
            val percent = if (allowance.level > 0) governorPercent else minOf(50, governorPercent)
            fun side(px: Int) = (px.toLong() * percent / 100).toInt().coerceAtLeast(1)
            return DecodeSize(side(source.width), side(source.height))
        }

        fun transition(request: Transition): Transition =
            if (request.blur) request.copy(blur = allocate(Layer.Blur)) else request
    }
}
