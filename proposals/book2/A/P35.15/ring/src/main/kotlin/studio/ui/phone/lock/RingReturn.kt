package studio.ui.phone.lock

import studio.engine.query.Kind
import studio.engine.session.CallFact.Open
import studio.engine.session.CallSelector
import studio.ui.phone.lock.MidEpisodeReturn.*
import studio.ui.phone.shell.CallLayer

/** One paused visit. The host supplies the same director's focus callbacks and committed active time. */
internal class RingReturn(
    notices: List<Notice>,
    ringId: Int,
    cycleMs: Long,
    durationMs: Long,
    private val prefixMs: Long,
    private val selector: CallSelector,
    private val open: Open,
    private val gain: () -> Boolean,
    private val activeMs: () -> Long?,
    private val loss: () -> Unit,
) {
    data class Frame(val layer: CallLayer.Frame, val live: Live)

    private var reading = false
    private var position = prefixMs
    // The selected offer supplies the full budget. Only the tone restarts at zero.
    private val ring = if (cycleMs > 0 && prefixMs in 0L until durationMs) {
        Ring(ringId, cycleMs, durationMs - prefixMs)
    } else null
    private val view = MidEpisodeReturn(Saved(notices, windows = Windows(ring = ring)), "") { position }
    private val layer = CallLayer()
    private val lock = CallLayer.Underlay(CallLayer.Base.LOCK, open.id)
    val recap get() = view.screen as? Recap

    // The host claims the exact paused receipt before this presenter starts. A display cannot issue a grant.
    fun dismiss(shown: Recap): Frame? {
        if (reading || recap !== shown) return null
        val row = selector.callLog().entries.singleOrNull { it.id == open.id }
        if (ring == null || selector.ringingId != open.id || open.kind != Kind.Incoming ||
            row == null || row.contact != open.contact || row.storyMs != open.time || row.staged != open.staged
        ) {
            stop()
            return null
        }
        reading = true
        val accepted = try { gain() } finally { reading = false }
        if (view.screen === Closed) {
            loss()
            return null
        }
        if (!accepted || !view.dismiss(shown)) {
            stop()
            return null
        }
        return read(first = true)
    }

    fun frame(): Frame? = read(first = false)

    private fun read(first: Boolean): Frame? {
        if (reading || view.screen !is Playing) return null
        reading = true
        val elapsed = try { activeMs() } finally { reading = false }
        if (view.screen !is Playing) {
            loss()
            return null
        }
        if (elapsed != null && elapsed >= position && (!first || elapsed == prefixMs) &&
            selector.ringingId == open.id
        ) {
            position = elapsed
            val live = view.live() ?: return null
            if (live.remaining.ring != null) return Frame(layer.update(selector, open.id, lock, position), live)
        }
        stop()
        return null
    }

    fun stop() {
        if (view.suspendPlay() != null && !reading) loss()
    }
}
