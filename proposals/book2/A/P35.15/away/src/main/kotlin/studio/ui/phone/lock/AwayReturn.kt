package studio.ui.phone.lock

import studio.ui.phone.lock.MidEpisodeReturn.*
import studio.ui.phone.scene.AwayScene

/** One retained untimed departure. Capture once at the first pause, under the selected UI writer. */
internal class AwayReturn private constructor(
    private val shell: AwayScene,
    private val departure: Long,
    private val selected: () -> AwayScene.Frame?,
    private var memory: AwayScene.Memory,
    saved: Saved,
) {
    private val frame = shell.frame
    private val limit = checkNotNull(saved.scene).beatCount
    private var view = presenter(saved)
    private var paused = true
    private var checking = false

    private fun presenter(saved: Saved) = MidEpisodeReturn(saved, "") { error("Away scene sampled a clock") }

    private fun current(): Boolean {
        if (checking || view.screen === Closed) return false
        checking = true
        try {
            if (selected() === frame && shell.memory === memory) return view.screen !== Closed
        } finally {
            checking = false
        }
        retire()
        return false
    }

    val screen: Screen get() = if (!paused && current()) view.screen else Closed

    fun resume(): Boolean {
        if (!paused || !current()) return false
        paused = false
        return true
    }

    fun dismiss(shown: Screen): Boolean = shown === screen && view.dismiss(shown)

    /** Present one committed director beat. A refusal must leave the saved offset unchanged. */
    fun reveal(shown: Playing, position: Int, beat: AwayScene.Beat): Boolean {
        if (shown !== screen || position !in 0 until limit) return false
        if (!shell.reveal(departure, position, beat)) return false
        memory = checkNotNull(shell.memory)
        check(view.revealNext() == position)
        return true
    }

    fun pause(): Boolean {
        if (screen === Closed) return false
        view = presenter(checkNotNull(view.suspendPlay()))
        paused = true
        return true
    }

    fun retire() {
        view.suspendPlay()
    }

    companion object {
        fun capture(
            shell: AwayScene,
            departure: Long,
            saved: Saved,
            selected: () -> AwayScene.Frame?,
        ): AwayReturn? {
            val memory = shell.memory ?: return null
            if (saved.windows != Windows() || saved.scene?.revealedCount != memory.beats.size) return null
            return AwayReturn(shell, departure, selected, memory, saved).takeIf { it.current() }
        }
    }
}
