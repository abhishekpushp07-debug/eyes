package studio.app.dev

import java.io.IOException
import studio.app.dev.HotReload.Active
import studio.app.dev.HotReload.Pack
import studio.app.dev.HotReload.Redraw

/** One serialized debug session. Keep the active journal frozen while a replacement waits for silence. */
internal class ReloadOwner<P : Any, W, I, H : Any>(
    private val initial: Active<W, I>,
    private val observe: (String) -> P?,
    private val selected: () -> P?,
    private val load: (P) -> Pack<W, I, H>?,
) {
    enum class Signal { TERMINAL, DRAINED }

    var redraw: Redraw<W, I, H>? = null
        private set
    private var pending: Pair<P, Redraw<W, I, H>>? = null
    private var output: Any? = null
    private var stop: (() -> Unit)? = null
    private var recover: (() -> Unit)? = null
    private var attached = true
    private var probing = false
    private var reattached = false
    private var changing = false
    private var reconcile = false
    private var departed = false

    /** Bind once per outgoing request. Keep this exact listener alive through cancellation and the final fade. */
    fun bindOutput(cut: () -> Unit): (Signal) -> Unit {
        return bindOutput({ emptySet() }, cut)
    }

    fun bindOutput(status: () -> Set<Signal>, cut: () -> Unit): (Signal) -> Unit {
        check(attached && output == null && !changing && !probing)
        val request = Any()
        output = request
        var terminal = false
        var drained = false
        fun report(signal: Signal) {
            if (output !== request) return
            when (signal) {
                Signal.TERMINAL -> terminal = true
                Signal.DRAINED -> drained = true
            }
            if (terminal && drained) {
                output = null
                recover = null
                stop = null
                applyIfSilent()
            }
        }
        recover = { reply { status().forEach(::report) } }
        stop = cut
        return ::report
    }

    /** On reattachment, recover lost callbacks only from the request that owns this cut. */
    fun setAttached(value: Boolean) {
        val returning = value && !attached
        attached = value
        if (!value) departed = true
        if (probing && returning) reattached = true
        if (!value || probing) return
        probing = true
        reattached = false
        try {
            recover?.invoke()
            // A surface may be replaced inside status. Coalesce once without polling a flapping host.
            if (reattached && attached) recover?.invoke()
        } finally {
            probing = false
            applyIfSilent()
        }
    }

    fun changed(name: String) {
        check(!changing)
        changing = true
        reconcile = false
        try {
            val pin = reply { observe(name) } ?: return
            pending = null
            val next = reply { HotReload.changed(pin, selected, redraw?.active ?: initial, load) } ?: return
            pending = pin to next
            reconcile = true
            val cut = stop
            stop = null
            if (cut != null) reply(cut)
        } finally {
            changing = false
            // An empty observation alone cannot retry a deferred selection.
            if (reconcile) applyIfSilent()
        }
    }

    // A lost reply cannot retract inline evidence or prove that queued audio has stopped.
    private fun <T> reply(call: () -> T): T? = try {
        call()
    } catch (_: IOException) {
        null
    }

    private fun applyIfSilent() {
        if (!attached || probing || output != null) return
        if (changing) {
            // A real drain or attachment during observation still needs its own reconciliation.
            reconcile = true
            return
        }
        val (pin, next) = pending ?: return
        // Selection may synchronously notify us that the surface has departed.
        changing = true
        try {
            // A returning surface needs its own selection read. Bound synchronous churn.
            repeat(2) {
                departed = false
                val current = try {
                    selected()
                } catch (_: IOException) {
                    // A returning surface still needs its read if the departing one lost its reply.
                    if (departed && attached) return@repeat
                    // An unavailable selection proves neither withdrawal nor permission to draw.
                    return
                }
                if (!attached) return
                // A departed surface can report a stale pin or no selection at all.
                if (departed) return@repeat
                pending = null
                if (current === pin) redraw = next
                return
            }
        } finally {
            changing = false
        }
    }
}
