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
        val frame = away.frame
        val resumed = access.current
        val shell = mounted()
        // A mount lookup can synchronously select and bind the same page for a newer frame.
        if (away.frame !== frame) return@ReturnToPhone
        val old = active
        active = null
        old?.let {
            it.suspendPlay()
            cancelSpeech(it)
        }

        // Cancellation can send a late completion or select a different frame synchronously.
        fun current() = mounted() === shell && resumed() && away.frame === frame
        if (shell == null || !current()) return@ReturnToPhone
        var available = true
        try {
            open(target) bind@{ saved, labels ->
                if (!available || saved.scene != null || saved.windows != Windows()) return@bind null
                available = false
                if (!current() || shell.state.current != target) return@bind null
                val visit = shell.pageVisit.value ?: return@bind null
                fun visible() = current() && shell.pageVisit.value === visit
                val view = Return(saved, labels, { error("No scene") }, ::visible) {
                    error("No clock on an ordinary page")
                }
                // Snapshotting caller-owned lists can also reenter navigation.
                if (!visible()) return@bind null
                active = view
                view
            }
        } finally {
            available = false
        }
    }
}
