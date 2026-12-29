package studio.ui.phone.lock

import studio.ui.phone.lock.MidEpisodeReturn.*

/** One serial return to a paused director. Only its selected host measures time during play. */
internal class TimedReturn<H : Any>(saved: Saved, line: String, private val attach: () -> H?) {
    init {
        require(saved.windows.timed && saved.windows.ring == null)
    }

    // Use the presenter only for the frozen screens. Never start a parallel countdown.
    private val view = MidEpisodeReturn(saved, line) { 0L }
    private val hasHeading = saved.scene != null
    private var selecting = false
    val screen get() = view.screen
    var host: H? = null
        private set

    fun dismiss(shown: Screen): Boolean {
        if (shown !== screen || selecting || host != null) return false
        if (shown is Recap || (shown is ResumeNotice && hasHeading)) return view.dismiss(shown)
        if (shown !is ResumeNotice && shown !is Heading) return false
        selecting = true
        try {
            val selected = attach() ?: return false
            check(view.dismiss(shown) && screen is Playing)
            host = selected
            return true
        } finally {
            selecting = false
        }
    }

    fun revealNext(): Int? = view.revealNext()

    /** Backgrounding before play cancels every dismissal without sampling the director. */
    fun cancel(): Saved? = if (selecting || host != null) null else view.suspendPlay()
}
