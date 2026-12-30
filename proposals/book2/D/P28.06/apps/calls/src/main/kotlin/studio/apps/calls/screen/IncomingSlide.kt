package studio.apps.calls.screen

import kotlin.math.abs

/** One pointer sequence on an answer or decline control. The host supplies its travel threshold in pixels. */
internal class IncomingSlide(
    private val window: IncomingCall.Window,
    private val control: Control,
    private val thresholdPx: Float,
) {
    private var pending = control != Control.Message && thresholdPx.isFinite() && thresholdPx > 0 &&
        window.enabled(control)

    fun finish(dxPx: Float, dyPx: Float, nowMs: Long) {
        if (!pending) return
        pending = false
        val travel = if (control == Control.Answer) -dyPx else dyPx
        if (dxPx.isFinite() && dyPx.isFinite() && travel >= thresholdPx && travel > abs(dxPx)) {
            window.press(control, nowMs)
        } else {
            window.sample(nowMs)
        }
    }
}
