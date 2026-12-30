package studio.media.call

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A single-use grant issued by the selected session, never reconstructed from a save. */
class VoiceOwner(val kind: Kind) {
    enum class Kind { CALL, RECORDING, NOTE }
    internal var spent = false
}

/** Session operations run on one serialized dispatcher. Release consumes the exact grant. */
class VoicePath {
    private val held = MutableStateFlow<VoiceOwner?>(null)
    val current: StateFlow<VoiceOwner?> = held.asStateFlow()

    fun acquire(owner: VoiceOwner): Boolean {
        if (owner.spent || held.value != null) return false
        owner.spent = true
        held.value = owner
        return held.value === owner
    }

    fun release(owner: VoiceOwner) {
        held.compareAndSet(owner, null)
    }
}

/** Retain this occurrence outside both restorable call projections. Only the director issues it. */
class CallOccurrence(internal val incoming: Boolean, internal val ringtone: String? = null) {
    internal val grant = VoiceOwner(VoiceOwner.Kind.CALL)
    internal var answered = false
    internal var retired = false
    internal var connected = false
    internal var claimed = false
}

/** Replacing a mix cancels previous loops and vibration. Blips play once per transition. */
data class CallMix(
    val cueLoop: String? = null,
    val ringHaptic: Boolean = false,
    val blip: String? = null,
    val voiceBed: String? = null,
    val line: String? = null,
) {
    val duckBed: Boolean get() = line != null
}

/** Session-scoped. The host installs synchronous non-throwing output and serializes selection with calls. */
class CallAudio(
    private val path: VoicePath,
    private val output: (CallMix) -> Unit,
) {
    private var selected: CallOccurrence? = null
    private var visible = true
    private var changing = false
    private var mix = CallMix()
    class Listener internal constructor()
    private var listener: Listener? = null
    private var pauseStamp = Any()

    private inline fun change(block: () -> Boolean): Boolean {
        if (changing) return false
        changing = true
        return try { block() } finally { changing = false }
    }

    private fun apply(next: CallMix) {
        mix = next
        output(next)
    }

    private fun silence(call: CallOccurrence?) {
        // A stopped incoming ring waiting for its first grant has no output left to stop.
        if (call?.incoming == true && call.answered && !call.connected && mix == CallMix()) return
        apply(CallMix())
    }

    // A null authority fails closed. A withdrawn occurrence cannot be reselected by a stale host.
    fun select(next: CallOccurrence?): Boolean = change {
        if (next === selected) return@change true
        if (next?.claimed == true) return@change false
        next?.claimed = true // Bind to one host before stopping the old output can call back.
        selected?.let { stop(it, false) }
        selected = next
        true
    }

    /** A paused call keeps its exact voice grant. A host in transition cannot certify ownership. */
    fun holdsVoice(call: CallOccurrence, grant: VoiceOwner = call.grant): Boolean =
        !changing && selected === call && call.connected && grant === call.grant && path.current.value === grant

    /** Supervisor only. Delayed callbacks must supply the listener from their own interval. */
    fun pause(call: CallOccurrence): Boolean = selected === call && show(false)

    fun resumeRing(call: CallOccurrence): Boolean =
        listener == null && !call.answered && resume(call) { ring(call) }

    /** Check the selected direction after director reads and before claiming a silent ring. */
    fun canListenRing(call: CallOccurrence, incoming: Boolean): Boolean =
        !changing && selected === call && call.incoming == incoming && !call.answered &&
            listener == null && mix.cueLoop == null

    /** Seal the silent performed ring before a terminal write can call back or lose its reply. */
    fun retireRing(call: CallOccurrence): Boolean {
        if (!canListenRing(call, incoming = true)) return false
        call.answered = true
        call.retired = true
        return true
    }

    fun ringRetired(call: CallOccurrence): Boolean =
        !changing && selected === call && call.retired && !call.connected &&
            listener == null && mix.cueLoop == null

    /** Release this listener in silence before a connected writer can take over. */
    fun listenRing(call: CallOccurrence): Listener? {
        if (!canListenRing(call, call.incoming) || !resumeRing(call)) return null
        return Listener().also { listener = it }
    }

    fun ringing(call: CallOccurrence, owner: Listener): Boolean =
        !changing && selected === call && listener === owner && !call.answered && mix.cueLoop != null

    fun resumeConnected(call: CallOccurrence, bed: String?, line: String?): Boolean =
        !call.retired && listener == null && resume(call) { start(call, bed, line) }

    fun listen(call: CallOccurrence, bed: String?, line: String?): Listener? =
        listenSelected(call, bed, line) { !call.retired }

    /** Only a silent interval can reuse a connected call's grant. A first gain still has to acquire it. */
    fun canListen(call: CallOccurrence): Boolean =
        !changing && selected === call && listener == null &&
            (if (call.connected) !visible && path.current.value === call.grant else !call.grant.spent)

    /** Check the writer's selection and Active receipt before and after a new reservation. */
    fun listenSelected(call: CallOccurrence, bed: String?, line: String?, confirmed: () -> Boolean): Listener? {
        // A replacement can start and pause inside confirmed(), restoring the same silent mix and grant.
        val before = pauseStamp
        if (!canListen(call) || !confirmed() || pauseStamp !== before || !canListen(call) ||
            !resume(call) { start(call, bed, line, confirmed) }) return null
        return Listener().also { listener = it }
    }

    fun listening(call: CallOccurrence, owner: Listener): Boolean =
        listener === owner && holdsVoice(call)

    fun pause(call: CallOccurrence, owner: Listener): Boolean = listener === owner && pause(call)

    private inline fun resume(call: CallOccurrence, play: () -> Boolean): Boolean {
        if (selected !== call || !show(true)) return false
        var started = false
        try {
            started = play()
            return started
        } finally {
            if (!started) show(false) // A cancelled confirmation can still have an ordinary ring to stop.
        }
    }

    internal fun show(show: Boolean): Boolean = change {
        if (visible == show) return@change true
        visible = show
        if (!show) {
            pauseStamp = Any()
            listener = null
            silence(selected)
        }
        true
    }

    internal fun ring(call: CallOccurrence): Boolean = change {
        if (!visible || selected !== call || call.answered) return@change false
        if (mix.cueLoop == null) {
            val tone = if (call.incoming) call.ringtone?.takeIf { it.isNotBlank() } ?: "ring" else "ringback"
            apply(CallMix(cueLoop = tone, ringHaptic = call.incoming))
        }
        true
    }

    internal fun connect(call: CallOccurrence, bed: String?, line: String?): Boolean =
        !call.retired && start(call, bed, line)

    private fun start(
        call: CallOccurrence, bed: String?, line: String?, confirmed: () -> Boolean = { true },
    ): Boolean = change {
        if (!visible || selected !== call || listener != null) return@change false
        val first = !call.connected
        call.answered = true
        if (first && !path.acquire(call.grant)) {
            if (mix.cueLoop != null) apply(CallMix())
            return@change false
        }
        if (first) {
            // Publishing the grant can synchronously withdraw the selection before the first sound.
            try {
                call.connected = confirmed() && path.current.value === call.grant
            } finally {
                if (!call.connected) path.release(call.grant)
            }
            if (!call.connected) return@change false
        } else if (path.current.value !== call.grant) return@change false
        if (first || mix.voiceBed != bed || mix.line != line) {
            apply(CallMix(blip = if (first) "connect" else null, voiceBed = bed, line = line))
            if (path.current.value !== call.grant) {
                visible = false
                apply(CallMix())
                return@change false
            }
        }
        true
    }

    fun end(call: CallOccurrence): Boolean = change {
        if (selected !== call) return@change false
        stop(call, visible)
        true
    }

    private fun stop(call: CallOccurrence, audible: Boolean) {
        selected = null
        listener = null
        if (audible && (!call.retired || call.connected)) apply(CallMix(blip = "end")) else silence(call)
        if (call.connected && path.current.value === call.grant) path.release(call.grant)
    }
}
