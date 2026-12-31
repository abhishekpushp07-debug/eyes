package studio.ui.phone.scene

import studio.kernel.StoryClock

/** Retain alongside both layers for one director visit. Only a new visit can issue another heading. */
internal class SceneTransitions(private val layer: PlaceSceneLayer) {
    data class Heading(val text: String, val time: StoryClock?)
    enum class Target { PHONE, PLACE }

    inner class Handle internal constructor(val target: Target) {
        fun press(): Boolean {
            if (handle !== this) return false
            layer.bind(null)
            showPlace = target == Target.PLACE
            handle = Handle(if (showPlace) Target.PHONE else Target.PLACE)
            return true
        }
    }

    private var entered = false
    private var ended = false
    private var inHand = false
    var showPlace = false
        private set
    var handle: Handle? = null
        private set

    fun owns(candidate: PlaceSceneLayer) = candidate === layer

    /** Joined spans can change phone mode without publishing another start. */
    fun stage(phoneInHand: Boolean, heading: String?, time: StoryClock?): Heading? {
        if (ended || entered && phoneInHand == inHand) return null
        layer.bind(null)
        inHand = phoneInHand
        showPlace = true
        handle = if (inHand) Handle(Target.PHONE) else null
        if (entered) return null
        entered = true
        return heading?.let { Heading(it, time.takeIf { inHand }) }
    }

    fun leave() {
        ended = true
        layer.bind(null)
        showPlace = false
        handle = null
    }

    /** Read normalized motion progress inside graphicsLayer. A black base separates the sleep fades. */
    fun transform(fraction: Float, reduced: Boolean, phone: Boolean, output: LayerTransform) {
        // An invalid frame must not bring the phone back over an away scene.
        val animate = !reduced && fraction.isFinite()
        val p = if (animate) fraction.coerceIn(0f, 1f) else if (showPlace) 1f else 0f
        val alpha = if (phone) 1f - p else p
        when {
            !inHand -> output.set((2f * alpha - 1f).coerceAtLeast(0f), 1f, 0f)
            phone && animate -> output.set(alpha, 1f - 0.08f * p, 0.9f * p)
            else -> output.set(alpha, 1f, 0f)
        }
    }
}

/** Shift is expressed as a fraction of each axis towards the bottom trailing corner. */
internal fun interface LayerTransform {
    fun set(alpha: Float, scale: Float, shift: Float)
}
