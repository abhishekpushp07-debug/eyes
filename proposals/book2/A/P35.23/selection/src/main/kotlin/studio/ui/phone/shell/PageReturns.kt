package studio.ui.phone.shell

import studio.ui.phone.lock.MemoryA11y.Labels
import studio.ui.phone.lock.MemoryA11y.Return
import studio.ui.phone.lock.MidEpisodeReturn.Saved
import studio.ui.phone.lock.MidEpisodeReturn.Windows
import studio.ui.phone.scene.AwayScene
import studio.ui.phone.scene.ReturnToPhone

/** One per playback. Stop speech by presenter. Bind once, synchronously, after committing the app page. */
internal class PageReturns<R>(
    away: AwayScene,
    access: ResumeAccess,
    mounted: () -> ShellController<R>?,
    cancelSpeech: (Return) -> Unit,
    open: (PhoneRoute.App<R>, (Saved, Labels) -> Return?) -> Unit,
) {
    private var active: Return? = null

    val phone = ReturnToPhone<PhoneRoute.App<R>>(away) { target ->
        val shell = mounted()
        val resumed = access.current
        val frame = away.frame
        val old = active
        active = null
        old?.let {
            it.suspendPlay()
            cancelSpeech(it)
        }

        // Cancellation can send a late completion or select a different frame synchronously.
        fun current() = resumed() && mounted() === shell && away.frame === frame
        if (shell == null || !current()) return@ReturnToPhone
        var available = true
        try {
            open(target) bind@{ saved, labels ->
                if (!available || !current() || shell.state.current != target) return@bind null
                if (saved.scene != null || saved.windows != Windows()) return@bind null
                val page = access.pageReturn(mounted)
                if (!page()) return@bind null
                val view = Return(saved, labels, { error("No scene") }, { page() && away.frame === frame }) {
                    error("No clock on an ordinary page")
                }
                available = false
                active = view
                view
            }
        } finally {
            available = false
        }
    }
}
