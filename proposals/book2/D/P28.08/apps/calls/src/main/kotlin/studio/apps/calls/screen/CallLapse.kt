package studio.apps.calls.screen

import studio.engine.director.CallTiming
import studio.engine.session.CallFact.LengthOnly

/** One retained director-side issuer. Screen recreation never restarts the animation clock. */
internal class CallLapse(private val reveal: (LengthOnly) -> Unit) {
    class Grant(val event: LengthOnly, val roomTone: Boolean)
    sealed interface Frame { val time: String }
    data class Connected(override val time: String, val roomTone: Boolean) : Frame
    data class NarrationRow(val text: String)
    data class Ended(val label: String, override val time: String, val narration: NarrationRow?) : Frame

    private val issued = mutableSetOf<String>()
    private var current: Grant? = null
    private var owner: Window? = null
    private lateinit var timer: CallTiming

    fun authorize(event: LengthOnly, roomTone: Boolean, animationMs: Long = 4000): Grant? {
        if (current != null || event.id.isBlank() || event.contact.isBlank() || event.seconds < 0) return null
        if (animationMs !in 2000L..8000L || !issued.add(event.id)) return null
        timer = CallTiming.lapse(event.seconds, animationMs)
        return Grant(event, roomTone).also { current = it }
    }

    fun withdraw(grant: Grant) {
        if (grant !== current) return
        current = null
        owner = null
    }

    fun attach(grant: Grant?, event: LengthOnly): Window? {
        if (grant == null || grant !== current || grant.event != event || owner != null) return null
        return Window(grant).also { owner = it }
    }

    inner class Window(private val grant: Grant) {
        private val live get() = owner === this && current === grant

        fun detach() {
            if (live) owner = null
        }

        /** Only active milliseconds. Hurry is separate from a zero-length sample. */
        fun advance(ms: Long = 0, hurry: Boolean = false) {
            if (!live || ms < 0) return
            val result = if (hurry) timer.hurry() else timer.advance(ms)
            if (result != CallTiming.Result.End) return
            withdraw(grant)
            reveal(grant.event)
        }

        fun frame(reduceMotion: Boolean): Connected? {
            if (!live) return null
            val seconds = grant.event.seconds.toLong()
            val total = timer.animationMs * timer.animationMs
            val left = timer.remainingMs * timer.remainingMs
            // Quadratic ease-out. At 8,000 ms even Int.MAX_VALUE seconds fit exactly in Long.
            val shown = if (reduceMotion) seconds else seconds * (total - left) / total
            return Connected(callTime(shown), grant.roomTone)
        }
    }
}

/** Only the writer's revealed terminal fact belongs on the ended screen. */
internal fun LengthOnly.ended(label: String) = CallLapse.Ended(
    label, callTime(seconds.toLong()), note?.takeIf { it.isNotBlank() }?.let(CallLapse::NarrationRow)
)
