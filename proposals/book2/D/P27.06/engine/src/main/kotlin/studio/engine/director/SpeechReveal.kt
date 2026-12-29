package studio.engine.director

import studio.engine.query.RecordingRow
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.SpeechProfile

/**
 * One writer per take. The director supplies resolved beats in reveal order and advances
 * active time from zero. Publication time is independent of the compiled recording offset.
 *
 * [publish] is synchronous. Calling back into this queue during publication throws
 * [IllegalStateException] before any mutation. A publisher failure propagates after the
 * event's state transition. The owner can resume without replaying the failed event.
 */
internal class SpeechReveal(
    private val thread: ThreadId,
    private val pacing: PacingMath,
    private val pace: Pace,
    private val publish: (Long, Event) -> Unit,
) {
    sealed interface Beat {
        val offsetMs: Long
    }

    data class Line(
        val contact: ContactId,
        val text: String,
        val profile: SpeechProfile,
        override val offsetMs: Long,
        val mine: Boolean = false,
    ) : Beat {
        init {
            require(text.isNotBlank())
        }
    }

    data class ForeignNotice(val context: ThreadId, override val offsetMs: Long) : Beat, Event

    sealed interface Event

    data class Speaking(val contact: ContactId, val durationMs: Long) : Event

    data class Revealed(val row: RecordingRow) : Event

    private enum class Phase { READY, ANSWER, TAP, SPEAKING }

    private val queue = ArrayDeque<Beat>()
    private var phase = Phase.READY
    private var nowMs = 0L
    private var dueMs = 0L
    private var lastOffsetMs = 0L
    private var hasSpoken = false
    private var publishing = false

    private fun checkOutsideCallback() {
        check(!publishing) { "SpeechReveal cannot be controlled from its publish callback" }
    }

    private fun emit(event: Event) {
        publishing = true
        try {
            publish(nowMs, event)
        } finally {
            publishing = false
        }
    }

    fun enqueue(beat: Beat) {
        checkOutsideCallback()
        require(beat !is ForeignNotice || beat.context != thread)
        require(beat.offsetMs >= lastOffsetMs)
        lastOffsetMs = beat.offsetMs
        queue.addLast(beat)
        advanceTo(nowMs)
    }

    fun tap() {
        checkOutsideCallback()
        if (phase != Phase.TAP) return
        speak(queue.first() as Line)
        advanceTo(nowMs)
    }

    fun hurry() {
        checkOutsideCallback()
        when (phase) {
            Phase.READY, Phase.TAP -> return
            Phase.ANSWER -> speak(queue.first() as Line, hurried = true)
            Phase.SPEAKING -> dueMs = nowMs
        }
        advanceTo(nowMs)
    }

    fun advanceTo(activeMs: Long) {
        checkOutsideCallback()
        require(activeMs >= nowMs)
        while (queue.isNotEmpty()) {
            val beat = queue.first()
            if (beat is ForeignNotice) {
                queue.removeFirst()
                emit(beat)
                continue
            }
            val line = beat as Line
            when (phase) {
                Phase.READY -> {
                    if (line.mine) {
                        phase = Phase.TAP
                    } else {
                        val pause = if (hasSpoken) line.profile.answerPauseMs.toLong() else 0L
                        dueMs = Math.addExact(nowMs, pacing.scale(pause, pace))
                        phase = Phase.ANSWER
                    }
                }
                Phase.TAP -> break
                Phase.ANSWER, Phase.SPEAKING -> {
                    if (dueMs > activeMs) break
                    nowMs = dueMs
                    if (phase == Phase.ANSWER) {
                        speak(line)
                    } else {
                        queue.removeFirst()
                        phase = Phase.READY
                        hasSpoken = true
                        val speaker = line.contact.takeUnless { line.mine }
                        emit(Revealed(RecordingRow(line.offsetMs, speaker, line.text, line.mine)))
                    }
                }
            }
        }
        nowMs = activeMs
    }

    private fun speak(line: Line, hurried: Boolean = false) {
        val duration = if (hurried) 0L else pacing.scale(line.profile.durationMs(line.text), pace, typing = true)
        dueMs = Math.addExact(nowMs, duration)
        phase = Phase.SPEAKING
        emit(Speaking(line.contact, duration))
    }
}
