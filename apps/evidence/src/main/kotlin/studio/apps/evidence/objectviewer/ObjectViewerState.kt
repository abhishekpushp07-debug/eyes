package studio.apps.evidence.objectviewer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal enum class ViewerPhase { LOADING, SHOWING, STILLS, CLOSING, CLOSED }

/**
 * Retain the still layer until the renderer has actually presented a frame.
 * The host polls alpha on the layer path while a transition is running.
 */
internal class ObjectViewerState<A : Any, R : Any, Q : Any>(
    private val asset: A,
    use3d: Boolean,
    private val release3d: () -> Unit,
    private val submit: (question: Q, asset: A, region: R) -> Unit,
) {
    private var attached = use3d
    private var question by mutableStateOf<Q?>(null)
    val activeQuestion: Q? get() = question
    val hasQuestion: Boolean get() = question != null
    val acceptsParts: Boolean get() = hasQuestion && (phase == ViewerPhase.SHOWING || phase == ViewerPhase.STILLS)
    private var epoch by mutableLongStateOf(FIRST_TOKEN)
    val answerVersion: Long get() = epoch
    private var transitionStart = START_MS
    private var closingAlpha = OPAQUE
    var phase by mutableStateOf(if (use3d) ViewerPhase.LOADING else ViewerPhase.STILLS)
        private set
    var answer by mutableStateOf<R?>(null)
        private set

    fun firstFrame(timeMs: Long) {
        if (phase != ViewerPhase.LOADING) return
        transitionStart = timeMs
        phase = ViewerPhase.SHOWING
    }

    fun stillAlpha(timeMs: Long): Float {
        val progress = ((timeMs - transitionStart).toFloat() / FADE_MS).coerceIn(TRANSPARENT, OPAQUE)
        return when (phase) {
            ViewerPhase.SHOWING -> OPAQUE - progress
            ViewerPhase.CLOSING -> closingAlpha + (OPAQUE - closingAlpha) * progress
            else -> OPAQUE
        }
    }

    fun showStills() {
        if (phase != ViewerPhase.LOADING && phase != ViewerPhase.SHOWING) return
        phase = ViewerPhase.STILLS
        dismissAnswer()
        detach()
    }

    /** Null means no open question accepts a part. Expire asynchronous picks on a question change. */
    fun question(eligible: Q?) {
        if (eligible == question) return
        dismissAnswer()
        question = eligible
    }

    fun beginPick(): Long? {
        if (phase != ViewerPhase.SHOWING || question == null) return null
        dismissAnswer()
        return epoch
    }

    fun picked(
        token: Long,
        region: R?,
    ) {
        if (token == epoch && phase == ViewerPhase.SHOWING) {
            epoch++
            if (region != null) select(region)
        }
    }

    fun select(region: R) {
        if (question == null || (phase != ViewerPhase.SHOWING && phase != ViewerPhase.STILLS)) return
        epoch++
        answer = region
    }

    fun dismissAnswer() {
        epoch++
        answer = null
    }

    /** A queued button action belongs to the answer that was displayed when it was offered. */
    fun answerAction(action: () -> Unit): () -> Unit {
        val displayed = epoch
        return { if (displayed == epoch) action() }
    }

    fun confirm() {
        val active = question ?: return
        val choice = answer ?: return
        dismissAnswer()
        submit(active, asset, choice)
    }

    fun close(timeMs: Long) {
        if (phase == ViewerPhase.CLOSED || phase == ViewerPhase.CLOSING) return
        dismissAnswer()
        closingAlpha = stillAlpha(timeMs)
        transitionStart = timeMs
        phase = ViewerPhase.CLOSING
        if (closingAlpha == OPAQUE) dispose()
    }

    fun finishTransition(timeMs: Long) {
        if (phase == ViewerPhase.CLOSING && stillAlpha(timeMs) == OPAQUE) dispose()
    }

    fun dispose() {
        phase = ViewerPhase.CLOSED
        dismissAnswer()
        detach()
    }

    private fun detach() {
        if (!attached) return
        attached = false
        release3d()
    }

    private companion object {
        const val FADE_MS = 180f
        const val OPAQUE = 1f
        const val TRANSPARENT = 0f
        const val START_MS = 0L
        const val FIRST_TOKEN = 0L
    }
}
