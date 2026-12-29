package studio.ui.phone.scene

import studio.kernel.PinId
import studio.ui.phone.shell.QuestionBar
import studio.ui.phone.shell.SurfaceRequest

/** One retained in-hand visit. Only the shell owns overlay results and the current pinned state. */
internal class SceneSurfaces<V>(private val visit: SceneTransitions, private val layer: PlaceSceneLayer) {
    class Frame<V> internal constructor(
        internal val handle: SceneTransitions.Handle,
        val place: SceneUi?,
        val surface: SurfaceRequest<V>?,
        val bar: QuestionBar?,
    )

    private var active: Frame<V>? = null

    /** Project the same revealed scene and active request after each shell change, including cover. */
    fun project(
        scene: SceneUi,
        request: SurfaceRequest<V>?,
        prompt: String?,
        glyph: String,
        pinned: Boolean,
        locked: Boolean,
    ): Frame<V>? {
        active = null
        if (locked || request != null) layer.bind(null)
        val handle = visit.handle ?: return null
        if (locked || scene.place != layer.backdrop.id) return null
        val bar = if (request == null) null else QuestionBar.visible(prompt, glyph, locked) ?: return null
        if (request != null && pinned && !request.canPin) return null
        // An expanded scene tool must never fall through to the last phone app.
        if (!visit.showPlace && request != null && !pinned) return null
        return Frame(handle, scene.takeIf { visit.showPlace }, request.takeUnless { pinned }, bar)
            .also { active = it }
    }

    /** Minimize an expanded tool in SurfaceLayer first. Wait for the authoritative pinned frame. */
    fun travel(origin: Frame<V>): Boolean {
        if (origin !== active || origin.surface != null || !origin.handle.press()) return false
        active = null
        return true
    }

    fun openPin(origin: Frame<V>, pin: PinId, open: (PinId) -> Unit): Boolean {
        if (origin !== active || origin.handle !== visit.handle || origin.surface != null) return false
        val scene = origin.place ?: return false
        if (pin !in scene.pins) return false
        active = null
        layer.bind(null)
        open(pin)
        return true
    }
}
