package studio.ui.phone.scene

import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.PlaceId

/** Retain for one performed interaction. The writer owns the timer, intent result and pin grant. */
internal class CameraShutter private constructor(private val layer: PlaceSceneLayer) {
    enum class Light { NONE, DIM, SAFE_PRESET }

    /** Only a fresh grant can request the transient shutter cue and frame-to-tray animation. */
    data class Shot(val pin: PinId, val cardArt: AssetId?, val light: Light, val fly: Boolean)

    inner class Button internal constructor(private val act: () -> Unit) {
        fun press(): Boolean {
            if (button !== this) return false
            button = null
            act()
            return true
        }
    }

    var button: Button? = null
        private set
    private var visible = false
    private var nudged = false
    private var finished = false

    /** Supply a fresh, occurrence-checked action on an authoritative opening. Null revokes it. */
    fun bind(act: (() -> Unit)?) {
        if (finished) return
        layer.bind(null)
        visible = act != null
        button = act?.let { Button(it) }
    }

    fun nudge(): Boolean {
        if (button == null || nudged) return false
        nudged = true
        return true
    }

    fun draw(canvas: PlaceCanvas, viewfinder: (Button) -> Unit) {
        val current = button ?: return
        layer.draw(canvas, availableDepth = null, allowDepth = false)
        viewfinder(current)
    }

    /** Called by the grant cursor only, using the revealed pin's bound art. */
    fun grant(pin: PinId, cardArt: AssetId?, noFlashes: Boolean, reduced: Boolean): Shot? {
        if (finished) return null
        dispose()
        if (!visible) return null
        val light = when {
            noFlashes -> Light.NONE
            reduced -> Light.DIM
            else -> Light.SAFE_PRESET
        }
        return Shot(pin, cardArt, light, fly = !reduced)
    }

    fun dispose() {
        button = null
        finished = true
    }

    companion object {
        /** Null is the ordinary, unperformed grant. Never intercept another scene's pin. */
        fun open(layer: PlaceSceneLayer, boundScene: PlaceId?): CameraShutter? =
            if (boundScene == layer.backdrop.id) CameraShutter(layer) else null
    }
}
