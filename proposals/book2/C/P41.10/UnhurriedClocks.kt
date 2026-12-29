package studio.ui.phone.time

import studio.engine.director.PlayerCountdown
import studio.engine.director.RealtimeRun
import studio.engine.director.TimePolicy
import studio.engine.director.TitleSession
import studio.engine.director.setTimePolicy
import studio.ui.phone.shell.SpanClock

/** Read the selected owner's state after input or a shade edit. No view owns a ticker. */
class UnhurriedClocks(private val session: TitleSession) {
    fun shade(policy: TimePolicy) = session.setTimePolicy(policy)

    data class Strip(val storyTime: String, val hairlineMs: Long?, val passAction: String?)
    data class Incoming(val description: String, val pulseMs: Long?, val controls: Controls)
    data class Controls(val answer: String?, val decline: String?, val message: String?)

    sealed interface Evening
    data class Ring(val label: SpanClock.Label) : Evening
    data class Steps(val completed: Int, val total: Int, val description: String) : Evening

    fun strip(clock: PlayerCountdown<*>, storyTime: String, passLabel: String): Strip? {
        if (clock.finished) return null
        require(storyTime.isNotBlank() && (!clock.canLetPass || passLabel.isNotBlank()))
        return Strip(storyTime, clock.remainingMs, passLabel.takeIf { clock.canLetPass })
    }

    fun incoming(clock: PlayerCountdown<*>, description: String, controls: Controls): Incoming? {
        if (clock.finished) return null
        require(description.isNotBlank())
        return Incoming(description, clock.remainingMs, controls)
    }

    /** Draw a Ring through the retained SpanClock. Count committed beats, never elapsed milliseconds. */
    fun evening(
        clock: SpanClock, sample: RealtimeRun.Checkpoint, haptics: Boolean,
        completed: Int, total: Int, describe: (Int, Int) -> String
    ): Evening? {
        clock.sample(sample.span, sample.rate, haptics)
        val label = clock.label ?: return null
        if (sample.rate != RealtimeRun.Rate.Untimed) return Ring(label)
        require(total > 0 && completed in 0..total)
        return Steps(completed, total, describe(completed, total).also { require(it.isNotBlank()) })
    }
}
