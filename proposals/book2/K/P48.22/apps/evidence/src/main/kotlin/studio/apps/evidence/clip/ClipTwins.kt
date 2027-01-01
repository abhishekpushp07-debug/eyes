package studio.apps.evidence.clip

import studio.ui.phone.media.ImagePoint

// One shared bar per visit. Only the host can validate the question and dispatch a preview.
internal class ClipTwins(
    private val steps: StepControls,
    private val zoom: ClipZoom,
    viewport: ImagePoint,
    private val nowMs: () -> Long,
    private val timeoutMs: Long,
    private val dispatch: (() -> Unit) -> Unit = { it() },
) {
    private val center = viewport * .5f
    private class Arm(val preview: ClipPreview, val start: Long)
    private var armed: Arm? = null
    private var pending: Arm? = null
    var revision = 0L
        private set
    val actions = ClipActions()

    // Retire in-flight presses, preserving a completed first press across ordinary redraws.
    fun rebind() {
        actions.invalidate()
        revision++
    }

    fun cancel() {
        rebind()
        armed = null
        pending = null
    }

    fun armedFor(shown: ClipPreview): Boolean {
        val pending = armed ?: return false
        val request = revision
        val now = nowMs()
        // A replacement can retain both the preview and the arm during the clock read.
        if (revision != request) return false
        // A timeout changes Confirm back to Arm without withdrawing the menu being built.
        if (shown !== pending.preview || now < pending.start || now - pending.start >= timeoutMs) armed = null
        return armed != null
    }

    fun press(shown: ClipPreview, second: Boolean, confirm: (ClipPreview) -> Unit) {
        if (second) {
            val attempt = armed ?: return
            if (!armedFor(shown)) return
            cancel()
            // The same preview can be armed again before the host delivers this press.
            pending = attempt
            try {
                dispatch {
                    if (pending === attempt) {
                        pending = null
                        confirm(shown)
                    }
                }
            } catch (failure: Throwable) {
                // The host may have kept the callback or started another attempt before failing.
                if (pending === attempt) pending = null
                throw failure
            }
        } else {
            // Navigation can cancel a first press without replacing the preview.
            cancel()
            val request = revision
            val start = nowMs()
            if (revision == request && start >= 0 && timeoutMs > 0) armed = Arm(shown, start)
        }
    }

    fun open(frame: Int) = steps.seek(frame)

    fun step(forward: Boolean) {
        steps.hold(forward)
        steps.tick()
        steps.release()
    }

    fun adjust(factor: Float = 1f, x: Int = 0, y: Int = 0) =
        zoom.onGesture(center, ImagePoint(x * center.x / 2, y * center.y / 2), factor)
}
