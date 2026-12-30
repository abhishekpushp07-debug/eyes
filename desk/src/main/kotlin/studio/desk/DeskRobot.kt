package studio.desk

import java.util.concurrent.Executors

/**
 * The one worker that plays, one hand after the other. A road can take seconds to find, so whoever asks for the [view]
 * gets the last one at once, and it says when the robot is still at it.
 */
internal class DeskRobot(
    private val play: DeskPlay,
) : AutoCloseable {
    private val worker = Executors.newSingleThreadExecutor()
    private var waiting = NOTHING
    private var turn = NOTHING

    val media: Map<String, Medium> get() = play.media

    @Volatile
    var view: DeskView = play.view()
        private set

    /**
     * Does [act] on the worker. Until then the view says what the robot is doing [meanwhile]. A hand that is meant for the
     * place it saw comes with the turn of that: in another window, or behind another hand, the desk may have moved on.
     */
    @Synchronized
    fun hand(
        meanwhile: String = "",
        seen: Int? = null,
        act: DeskPlay.() -> DeskView,
    ) {
        waiting++
        view = view.copy(message = meanwhile, busy = true)
        worker.execute {
            if (seen != null && seen != turn) {
                show(view.copy(message = MOVED))
            } else {
                // Whatever breaks in the engine or the robot, the writer reads it and the desk lives on.
                val next = runCatching { play.act() }.getOrElse { view.copy(message = "$FAULT: ${it.message ?: it}") }
                turn++
                show(next.copy(talk = next.talk.copy(turn = turn)))
            }
        }
    }

    override fun close() {
        worker.shutdownNow()
    }

    @Synchronized
    private fun show(next: DeskView) {
        waiting--
        view = next.copy(busy = waiting > NOTHING)
    }

    companion object {
        const val FAULT = "A fault to report"
        const val MOVED = "Nothing was done, because the desk has moved on since. This is where it stands now"
        private const val NOTHING = 0
    }
}
