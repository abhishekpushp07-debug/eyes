package studio.ui.phone.time

import studio.engine.director.PlayerCountdown
import studio.engine.director.RealtimeRun
import studio.engine.director.TimePolicy
import studio.engine.director.TitleSession
import studio.engine.director.setTimePolicy
import studio.ui.phone.shell.SpanClock

/** The serialized host supplies settings callbacks. No view owns a ticker. */
class UnhurriedClocks(private val session: TitleSession, private val settings: Settings? = null) {
    class Settings(val read: () -> TimePolicy, val write: (TimePolicy) -> Unit)
    private var revision = Any()

    private fun apply(policy: TimePolicy) {
        revision = Any()
        session.setTimePolicy(policy)
    }

    fun restore() = apply(checkNotNull(settings).read())

    /** A failed write leaves the previous policy and controls intact. Read back any nested edit. */
    fun shade(policy: TimePolicy) {
        settings?.write?.invoke(policy)
        apply(settings?.read?.invoke() ?: policy)
    }

    sealed interface Surface { val description: String }
    data class Strip(val storyTime: String, val hairlineMs: Long?, val passAction: String?) : Surface {
        override val description get() = storyTime
    }
    data class Incoming(
        override val description: String, val pulseMs: Long?, val controls: Controls, val passAction: String? = null
    ) : Surface
    data class Controls(val answer: String?, val decline: String?, val message: String?)

    sealed interface Evening : Surface
    data class Ring(val label: SpanClock.Label) : Evening {
        override val description get() = label.description
    }
    data class Steps(val completed: Int, val total: Int, override val description: String) : Evening

    enum class Action { Pass, Answer, Decline, Message, Step }
    class Button(val label: String, val press: () -> Boolean)

    /** Visible labels are also the accessible names. Route through the selected occurrence at activation. */
    fun buttons(
        surface: Surface, selected: () -> Boolean, nextBeat: String? = null, send: (Action) -> Boolean
    ): List<Button> {
        val ticket = revision
        var busy = false
        return buildList<Button> {
            fun addButton(name: String?, action: Action) {
                if (name == null) return
                require(name.isNotBlank() && none { it.label.trim().equals(name.trim(), ignoreCase = true) })
                add(Button(name) {
                    if (busy || ticket !== revision) false else {
                        busy = true
                        try {
                            selected() && ticket === revision && send(action)
                        } finally {
                            busy = false
                        }
                    }
                })
            }
            when (surface) {
                is Strip -> addButton(surface.passAction, Action.Pass)
                is Incoming -> {
                    addButton(surface.controls.answer, Action.Answer)
                    addButton(surface.controls.decline, Action.Decline)
                    addButton(surface.controls.message, Action.Message)
                    addButton(surface.passAction, Action.Pass)
                    require(isNotEmpty() || surface.pulseMs != null)
                }
                is Steps -> addButton(nextBeat, Action.Step)
                is Ring -> Unit
            }
        }
    }

    fun strip(clock: PlayerCountdown<*>, storyTime: String, passLabel: String): Strip? {
        if (clock.finished) return null
        return strip(storyTime, clock.remainingMs, passLabel.takeIf { clock.canLetPass })
    }

    fun strip(fuse: RealtimeRun.Fuse?, storyTime: String, passLabel: String): Strip? {
        val prompt = fuse?.prompt ?: return null
        return strip(storyTime, prompt.remainingMs.takeUnless { prompt.untimed }, passLabel.takeIf { prompt.untimed })
    }

    private fun strip(time: String, hairline: Long?, pass: String?): Strip {
        require(time.isNotBlank() && (pass == null || pass.isNotBlank()))
        return Strip(time, hairline, pass)
    }

    fun incoming(
        clock: PlayerCountdown<*>, description: String, controls: Controls, passLabel: String? = null
    ): Incoming? {
        if (clock.finished) return null
        require(description.isNotBlank() && (!clock.canLetPass || !passLabel.isNullOrBlank()))
        return Incoming(description, clock.remainingMs, controls, passLabel.takeIf { clock.canLetPass })
    }

    /** Count committed beats from the same visit. Discard edits during haptics or formatting. */
    fun evening(
        clock: SpanClock, visit: RealtimeRun, haptics: Boolean, total: Int, describe: (Int, Int) -> String
    ): Evening? {
        val sample = visit.checkpoint()
        val count = if (sample.rate == RealtimeRun.Rate.Untimed) {
            visit.journal().count { it is RealtimeRun.Reveal }
        } else 0
        val view = evening(clock, sample, haptics, count, total, describe)
        return view.takeIf { visit.checkpoint() === sample }
    }

    fun evening(
        clock: SpanClock, sample: RealtimeRun.Checkpoint, haptics: Boolean,
        completed: Int, total: Int, describe: (Int, Int) -> String
    ): Evening? {
        clock.sample(sample.span, sample.rate, haptics)
        val label = clock.label ?: return null
        if (sample.rate != RealtimeRun.Rate.Untimed) return Ring(label)
        require(completed in 0..total)
        return Steps(completed, total, describe(completed, total).also { require(it.isNotBlank()) })
    }
}
