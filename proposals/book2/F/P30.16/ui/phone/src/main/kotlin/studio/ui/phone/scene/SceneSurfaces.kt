package studio.ui.phone.scene

import studio.kernel.PinId
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.shell.OverlayOwner
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.QuestionBar
import studio.ui.phone.shell.SurfaceLayer
import studio.ui.phone.shell.SurfaceRequest

/** One retained visit. Capture the shell owner when its presentation commits, even on a same-key retry. */
internal class SceneSurfaces<T, V>(
    private val visit: SceneTransitions,
    private val layer: PlaceSceneLayer,
    private val shell: () -> PhoneUiState<*>,
    private val dispatch: (PhoneAction<Nothing>) -> Unit,
) {
    class Tool<T, V>(
        val request: SurfaceRequest<V>,
        val host: SurfaceLayer<T, V>,
        val owner: OverlayOwner,
        val prompt: String?,
        val glyph: String,
    )

    private var active: Frame? = null

    /** Project on a new revealed frame or shell change. Redraws reuse the same frame. */
    fun project(scene: SceneUi, tool: Tool<T, V>?): Frame? {
        active = null
        if (!visit.owns(layer)) return null
        val handle = visit.handle ?: return null
        layer.bind(null)
        val state = shell()
        val place = scene.takeIf { visit.showPlace }
        if (state.locked || scene.place != layer.backdrop.id || state.scene != place?.place) return null
        val overlay = state.overlay
        if (tool == null && overlay != null) return null
        if (tool != null) {
            if (overlay?.owner !== tool.owner || overlay.key != tool.request.key) return null
            if (overlay.pinned && !tool.request.canPin) return null
        }
        val bar = if (tool == null) null else QuestionBar.visible(tool.prompt, tool.glyph, state.locked) ?: return null
        return Frame(handle, state, place, tool, bar).also { active = it }
    }

    /** Bind the renderer to this host. The shell still validates and delivers the actual result. */
    inner class Frame internal constructor(
        private val handle: SceneTransitions.Handle,
        private val state: PhoneUiState<*>,
        private val scene: SceneUi?,
        private val tool: Tool<T, V>?,
        private val question: QuestionBar?,
    ) : SurfaceHost<T> {
        // A retry can replace a pinned question on the phone. Keep the return handle until the place is visible.
        private val request = tool?.request?.takeIf { scene != null && state.overlay?.pinned == false }
        private val current get() = this === active && handle === visit.handle && shell() === state

        // A redraw or accessibility read can arrive before the next projection.
        val place get() = if (current) scene else null
        val bar get() = if (current) question else null
        val surface get() = if (current) request else null
        private val expanded get() = if (surface != null) tool?.host else null

        override fun submit(target: T) { expanded?.submit(target) }
        override fun choose(optionIndex: Int) { expanded?.choose(optionIndex) }
        override fun dismiss() { expanded?.dismiss() }

        /** Reopening is only valid back at the place. Wait for the pinned projection before travel. */
        fun pin(pinned: Boolean) {
            if (current && scene != null) tool?.host?.pin(pinned)
        }

        fun travel(): Boolean {
            if (!current || request != null || !handle.press()) return false
            active = null
            // Only the shell route changes. PhoneReducer allows app navigation when that route is clear.
            dispatch(if (visit.showPlace) PhoneAction.EnterScene(layer.backdrop.id) else PhoneAction.LeaveScene)
            return true
        }

        fun openPin(pin: PinId, open: (PinId) -> Unit): Boolean {
            if (!current || request != null || scene == null || pin !in scene.pins) return false
            active = null
            layer.bind(null)
            open(pin)
            return true
        }
    }
}
