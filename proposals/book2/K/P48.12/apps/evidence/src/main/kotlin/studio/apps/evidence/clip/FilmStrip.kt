package studio.apps.evidence.clip

import studio.apps.evidence.clip.ClipViewer.Companion.POSTER
import studio.media.video.api.ClipRef

// The host draws one packed strip. Pointer changes never publish playback state.
internal class FilmStrip(clip: ClipRef) {
    private val count = clip.frameCount
    private var last = if (count > 0) 0 else POSTER
    private var target = POSTER
    private var dragging = false

    // Equal-width frame cells, including the right edge in the final cell.
    fun drag(x: Float, width: Float) {
        if (count <= 0 || !x.isFinite() || !width.isFinite() || width <= 0f) return
        target = (x.toDouble() / width * count).toInt().coerceIn(0, count - 1)
        dragging = true
    }

    fun lift(commit: (Int) -> Unit) {
        if (!dragging) return
        dragging = false
        commit(target)
    }

    fun cancel() {
        dragging = false
        target = POSTER
    }

    // Keep the line on the requested cell until the exact picture catches up.
    fun drawLine(displayed: Int): Int {
        if (displayed in 0 until count) {
            last = displayed
            if (!dragging && target == displayed) target = POSTER
        }
        return if (target == POSTER) last else target
    }
}
