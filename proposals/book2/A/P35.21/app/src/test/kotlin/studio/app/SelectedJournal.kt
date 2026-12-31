package studio.app

import kotlinx.coroutines.flow.StateFlow
import studio.kernel.Hash
import studio.kernel.Outcome
import kotlin.reflect.KClass

/** One serialized episode. The selected session owns one stable stream and immutable saves. */
internal class SelectedJournal<F : Any, S : Any, I : Any>(
    opening: F,
    private val selected: () -> StateFlow<F>?,
    private val playback: (F) -> Long,
    private val readPrimary: () -> Outcome<S>,
    private val inputs: (S) -> List<I>,
) {
    private val stream = checkNotNull(selected()) { "No selected session" }
    private val run = playback(opening)
    private var closed = false
    private var busy = false
    private var latest: S? = null

    init {
        requireLive(opening)
    }

    private fun requireLive(frame: F) {
        check(!closed) { "Closed episode" }
        val live = stream.value
        if (selected() !== stream || playback(live) != run) {
            closed = true
            error("Replaced session or playback")
        }
        check(frame === live) { "Stale frame" }
    }

    private fun read(frame: F): S {
        requireLive(frame)
        val saved = try {
            readPrimary()
        } finally {
            requireLive(frame)
        }
        return checkNotNull(saved.getOrNull()) { "Invalid primary save" }
    }

    // An owner callback can call back into this journal even on a single thread.
    private inline fun <T> exclusive(block: () -> T): T {
        check(!busy) { "Reentrant journal access" }
        busy = true
        try {
            return block()
        } finally {
            busy = false
        }
    }

    fun observe(frame: F, committed: Int, checkSource: (S, S?) -> Unit) = exclusive {
        val saved = read(frame)
        checkSource(saved, latest)
        val values = inputs(saved)
        check(values.size == committed) { "Save and committed count disagree" }
        latest?.let {
            val prefix = inputs(it)
            check(values.size >= prefix.size && values.subList(0, prefix.size) == prefix) { "Replaced journal prefix" }
        }
        requireLive(frame)
        latest = saved
    }

    fun finish(
        frame: F,
        committed: Int,
        canonical: (S) -> ByteArray,
        terminalHash: (S) -> Long,
    ): Map<KClass<out I>, Int> = exclusive {
        val terminal = read(frame)
        val saved = checkNotNull(latest) { "Missing journal evidence" }
        val values = inputs(saved)
        check(values.size == committed) { "Incomplete final journal" }
        check(terminalHash(terminal) == Hash.fnv1a64(canonical(saved).decodeToString())) { "Wrong compacted journal" }
        val delta = values.groupingBy { it::class }.eachCount()
        requireLive(frame)
        closed = true
        delta
    }
}
