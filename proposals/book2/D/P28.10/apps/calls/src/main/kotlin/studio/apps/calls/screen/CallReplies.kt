package studio.apps.calls.screen

import studio.apps.calls.RealInterruptions
import studio.apps.calls.RealInterruptions.Key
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
    private val expected: Line? = null,
) {
    data class Line(
        val occurrence: Long, val ringId: String, val option: Int,
        val contact: String, val thread: String, val text: String,
    )

    companion object {
        /** Resolve the original message in the selected direct thread before issuing any grant. */
        fun authorize(
            host: RealInterruptions,
            key: Key,
            selected: () -> Key?,
            resolve: (Key, Int) -> Line?,
        ): CallReplies? {
            // A journal-bound reply must claim and spend its own receipt via recover, even on a fresh host.
            if (key.directReply || key.occurrence <= 0 || selected() != key) return null
            val choice = key.offer as? Offer.Choice ?: return null
            val message = choice.message?.toIntOrNull() ?: return null
            val timeout = key.onTimeout ?: return null
            val ids = listOfNotNull(choice.answer, choice.decline, choice.message) + timeout.toString()
            if (ids.toSet() != ids.indices.map { it.toString() }.toSet()) return null
            val line = resolve(key, message) ?: return null
            val open = key.open
            if (line.occurrence != key.occurrence || line.ringId != open.id || line.option != message) return null
            if (line.contact != open.contact || line.thread.isBlank() || line.text.isBlank()) return null
            if (selected() != key) return null
            val grant = host.authorize(open, choice) ?: return null
            return CallReplies(host, grant, open, line.text, choice, line)
        }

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

    private fun outcome(log: CallLog) = log.entries.singleOrNull { it.id == open.id }
        ?.takeIf { it.contact == open.contact && it.storyMs == open.time && it.staged }?.kind

    /** Read both projections from one committed writer revision. A decline alone says nothing about text. */
    fun delivered(log: CallLog, committed: Line?): Boolean =
        expected != null && committed == expected && outcome(log) == Kind.Declined

    fun missed(log: CallLog, wording: String): String? =
        wording.takeIf { it.isNotBlank() && outcome(log) == Kind.Missed }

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
