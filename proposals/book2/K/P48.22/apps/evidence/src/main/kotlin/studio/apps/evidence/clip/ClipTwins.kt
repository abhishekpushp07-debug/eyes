package studio.apps.evidence.clip

import studio.ui.phone.media.ImagePoint

// One shared bar per visit. Only the host can validate the question and dispatch a preview.
internal class ClipTwins(
    private val steps: StepControls,
    private val zoom: ClipZoom,
    viewport: ImagePoint,
    private val nowMs: () -> Long,
    private val timeoutMs: Long,
) {
    private val center = viewport * .5f
    private var armed: ClipPreview? = null
    private var start = 0L

    fun cancel() {
        armed = null
    }

    fun armedFor(shown: ClipPreview): Boolean {
        val now = nowMs()
        if (shown !== armed || now < start || now - start >= timeoutMs) cancel()
        return armed != null
    }

    fun press(shown: ClipPreview, second: Boolean, confirm: (ClipPreview) -> Unit) {
        if (second) {
            if (!armedFor(shown)) return
            cancel()
            confirm(shown)
        } else {
            start = nowMs()
            armed = shown.takeIf { start >= 0 && timeoutMs > 0 }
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
