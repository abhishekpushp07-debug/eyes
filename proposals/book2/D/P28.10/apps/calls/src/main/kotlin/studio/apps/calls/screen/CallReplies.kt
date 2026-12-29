package studio.apps.calls.screen

import studio.apps.calls.RealInterruptions
import studio.engine.query.CallLog
import studio.engine.query.Kind
import studio.engine.session.CallFact.Open

/** The serial writer retains this binding across focus changes. A restored screen supplies only its checkpoint. */
internal class CallReplies private constructor(
    private val host: RealInterruptions,
    private val grant: RealInterruptions.Grant,
    private val open: Open,
    private val label: String,
    private val choice: Offer.Choice,
) {
    companion object {
        /** One message role per staged choice. The incoming grant owns the entire active interval. */
        fun authorize(
            host: RealInterruptions,
            open: Open,
            choice: Offer.Choice,
            label: String,
            onTimeout: String,
            durationMs: Long = choice.durationMs,
        ): CallReplies? {
            if (choice.message == null || label.isBlank() || onTimeout.isBlank()) return null
            if (onTimeout == choice.message || onTimeout == choice.answer || onTimeout == choice.decline) return null
            if (durationMs != choice.durationMs) return null
            val grant = host.authorize(open, choice) ?: return null
            return CallReplies(host, grant, open, label, choice)
        }
    }

    fun request(saved: RealInterruptions.Save): Visit? = host.request(grant, saved)?.let(::Visit)
    fun withdraw() = host.withdraw(grant)

    // A timeout intent alone cannot prove that the engine committed the missed call.
    fun missed(log: CallLog, wording: String): String? = wording.takeIf {
        wording.isNotBlank() && log.entries.any {
            it.id == open.id && it.contact == open.contact && it.storyMs == open.time &&
                it.staged && it.kind == Kind.Missed
        }
    }

    inner class Visit(private val focus: RealInterruptions.Focus) {
        private var sheet: Sheet? = null

        fun matches(owner: RealInterruptions, offer: Offer.Choice): Boolean =
            owner === host && offer == choice && host.owns(grant, focus)

        fun gain() = focus.gain()
        fun loss() = focus.loss()

        /** Active deltas only. Fill one dot in each third of the original interval. */
        fun sample(ms: Long): Int? {
            if (ms < 0) return null
            focus.advance(ms)
            if (!focus.playing) return null
            val elapsed = host.save?.activeMs ?: return null
            return 1 + (elapsed * 3 / choice.durationMs).toInt()
        }

        fun press(ms: Long, control: Control): Sheet? {
            val reply = focus.advance(ms, control) ?: return null
            return Sheet(reply).also { sheet = it }
        }

        inner class Sheet(private val reply: RealInterruptions.Focus.Reply) {
            val text get() = label.takeIf { focus.playing && sheet === this }

            fun cancel() {
                if (sheet !== this) return
                sheet = null
                reply.cancel()
            }

            fun choose(ms: Long) {
                if (sheet !== this || ms < 0) return
                sheet = null
                reply.confirm(ms)
            }
        }
    }
}
