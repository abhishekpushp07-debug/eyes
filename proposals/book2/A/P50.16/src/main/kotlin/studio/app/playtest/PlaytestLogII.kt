package studio.app.playtest

import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import studio.ui.hub.beta.BetaFeedback
import studio.ui.hub.beta.BetaFeedback.Event
import studio.ui.hub.beta.playtestRows

/** One beta session with a single writer. All time pairs use one monotonic clock in milliseconds. */
class PlaytestLogII private constructor() {
    companion object {
        fun open(isBeta: Boolean): PlaytestLogII? = if (isBeta) PlaytestLogII() else null
    }

    private val events = mutableListOf<Event>()
    private var valid = true

    fun opened(arrivedMs: Long, openedMs: Long) = record(Event.Arrival(elapsed(arrivedMs, openedMs)))

    fun waited(startedMs: Long, endedMs: Long, endedEarly: Boolean) =
        record(Event.Wait(elapsed(startedMs, endedMs), endedEarly))

    fun hinted(step: Int) = record(Event.Hint(step))

    fun timedOut(clock: Int) = record(Event.Timeout(clock))

    fun resumed(place: Int, leftMs: Long, returnedMs: Long) =
        record(Event.Away(place, elapsed(leftMs, returnedMs)))

    fun coached(instrument: Int) = record(Event.Coach(instrument))

    fun snapshot(): List<Event>? = if (valid) events.toList() else null

    fun retire() {
        valid = false
        events.clear()
    }

    /** Call only on explicit export into a trusted private temporary directory. */
    fun export(directory: File): File? {
        if (!valid || events.isEmpty()) return null
        val text = playtestRows(events) ?: return null
        var file: File? = null
        var complete = false
        try {
            file = File.createTempFile("playtest-", ".txt", directory)
            file.writeText(text, Charsets.UTF_8)
            complete = true
            return file
        } catch (failure: InterruptedIOException) {
            throw failure
        } catch (_: IOException) {
            return null
        } catch (_: SecurityException) {
            return null
        } finally {
            if (!complete) {
                try {
                    file?.delete()
                } catch (_: SecurityException) {
                    // Preserve the original failure. The private directory may need later cleanup.
                }
            }
        }
    }

    private fun elapsed(from: Long, to: Long) = if (from < 0 || to < from) -1L else to - from

    private fun record(event: Event): Boolean {
        if (!valid) return false
        if (events.size >= BetaFeedback.MAX_ITEMS || playtestRows(listOf(event)) == null) {
            retire()
            return false
        }
        return events.add(event)
    }
}
