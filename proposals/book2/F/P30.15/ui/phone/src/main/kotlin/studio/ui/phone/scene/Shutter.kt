package studio.ui.phone.scene

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.PlaceId

/** Retain for one performed interaction. The writer owns the timer, intent result and pin grant. */
internal class CameraShutter private constructor(
    private val layer: PlaceSceneLayer,
    private val visit: SceneTransitions,
    private val boundPin: PinId,
) {
    enum class Light { NONE, DIM, SAFE_PRESET }

    /** Only a fresh grant can request the transient shutter cue and frame-to-tray animation. */
    data class Shot(val pin: PinId, val cardArt: AssetId?, val light: Light, val fly: Boolean)

    inner class Button internal constructor(internal val handle: SceneTransitions.Handle, private val act: () -> Unit) {
        fun press(): Boolean {
            if (button !== this) return false
            pending = this
            act()
            return true
        }

        /** Only a rejected request can unblock a fresh binding before the grant arrives. */
        fun rejected() {
            if (pending !== this) return
            pending = null
            opening = null
        }

        fun nudge(): Boolean {
            if (button !== this || nudged) return false
            nudged = true
            return true
        }
    }

    private var opening: Button? = null
    private var pending: Button? = null
    private var nudged = false
    private var finished = false
    private val visible get() = opening?.takeIf { it.handle === visit.handle }
    val button get() = if (pending == null) visible else null

    /** Cover revokes input and transients, even when an act is still awaiting its result. */
    fun bind(act: (() -> Unit)?) {
        if (act == null) {
            opening = null
            return
        }
        if (finished || pending != null || !visit.showPlace) return
        val handle = visit.handle ?: return
        layer.bind(null)
        opening = Button(handle, act)
    }

    fun draw(canvas: PlaceCanvas, viewfinder: (Button) -> Unit) {
        val current = button ?: return
        layer.draw(canvas, availableDepth = null, allowDepth = false)
        if (button === current) viewfinder(current)
    }

    /** Called by the grant cursor only, using the revealed pin's bound art. */
    fun grant(pin: PinId, cardArt: AssetId?, noFlashes: Boolean, reduced: Boolean): Shot? {
        if (finished || pin != boundPin) return null
        val foreground = visible != null
        dispose()
        if (!foreground) return null
        val light = when {
            noFlashes -> Light.NONE
            reduced -> Light.DIM
            else -> Light.SAFE_PRESET
        }
        return Shot(pin, cardArt, light, fly = !reduced)
    }

    fun dispose() {
        opening = null
        pending = null
        finished = true
    }

    companion object {
        /** Null is the ordinary, unperformed grant. Never intercept another scene's pin. */
        fun open(layer: PlaceSceneLayer, visit: SceneTransitions, boundScene: PlaceId?, pin: PinId): CameraShutter? =
            if (boundScene == layer.backdrop.id && visit.owns(layer)) CameraShutter(layer, visit, pin) else null
    }
}
