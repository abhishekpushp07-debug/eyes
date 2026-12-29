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

    @Volatile
    var view: DeskView = play.view()
        private set

    /** Does [act] on the worker. Until then the view says what the robot is doing [meanwhile]. */
    @Synchronized
    fun hand(
        meanwhile: String = "",
        act: DeskPlay.() -> DeskView,
    ) {
        waiting++
        view = view.copy(message = meanwhile, busy = true)
        worker.execute {
            // Whatever breaks in the engine or the robot, the writer reads it and the desk lives on.
            show(runCatching { play.act() }.getOrElse { view.copy(message = "$FAULT: ${it.message ?: it}") })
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
        private const val NOTHING = 0
    }
}
