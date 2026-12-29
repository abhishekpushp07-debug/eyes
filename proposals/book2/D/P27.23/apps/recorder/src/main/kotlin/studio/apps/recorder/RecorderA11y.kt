package studio.apps.recorder

import studio.apps.recorder.live.LiveRecording
import studio.apps.recorder.live.SpokenChoice
import studio.apps.recorder.live.StopControl
import studio.engine.query.RecordingRow
import studio.kernel.ContactId

/** Retain on the serial writer for one authorized take, across view and focus changes. */
internal class RecorderA11y(
    private val take: LiveRecording,
    private val names: (ContactId?) -> String,
    private val stopLabel: String,
    private val activeMs: () -> Long,
    private val announce: (Announcement) -> Unit,
) {
    sealed interface Announcement
    data class PoliteLine(val speaker: String, val words: String) : Announcement
    data object StopAvailable : Announcement

    class Button(val label: String, val click: () -> Boolean)

    inner class Panel internal constructor(private val frame: LiveRecording.Frame, private val choice: SpokenChoice?) {
        val options: List<Button> get() = choice?.rows(frame).orEmpty().mapIndexed { index, words ->
            Button(words) { choice != null && choice.select(frame, index) }
        }

        val stop: Button? get() = if (canStop(frame)) {
            Button(stopLabel) { take.stop.press(frame) == StopControl.Feedback.ACT }
        } else null

        fun readTimeMs(): Long? = if (frame === take.frame()) take.timeMs(frame, activeMs()) else null
    }

    private var committed = emptyList<RecordingRow>()
    private var next = 0
    private var stopAnnounced = false
    private var presenting = false

    private fun canStop(frame: LiveRecording.Frame) = frame.state.speaking == null && take.stop.enabled(frame)

    /** On selector, focus, offer or hand changes only. Never feed a speaking preview or a draw tick. */
    fun present(choice: SpokenChoice? = null): Panel? {
        if (presenting || stopLabel.isBlank()) return null
        val frame = take.frame() ?: return null
        if (frame.hand == StopControl.Hand.BLOCKED) return null
        val rows = frame.rows
        // A row's append ordinal distinguishes even identical words and tied offsets.
        if (rows !== committed && (rows.size < committed.size || rows.subList(0, committed.size) != committed)) {
            return null
        }
        committed = rows
        presenting = true
        try {
            while (next < rows.size) {
                val row = rows[next]
                if (row.isNotification) {
                    next++
                    continue
                }
                if (row.text.isBlank() || row.mine != (row.speaker == null)) return null
                val name = names(row.speaker)
                if (name.isBlank() || frame !== take.frame()) return null
                next++ // An uncertain delivery must never be retried from a restored view.
                announce(PoliteLine(name, row.text))
                if (frame !== take.frame()) return null
            }
            if (!stopAnnounced && canStop(frame)) {
                stopAnnounced = true
                announce(StopAvailable)
                if (frame !== take.frame()) return null
            }
            return Panel(frame, choice)
        } finally {
            presenting = false
        }
    }
}
