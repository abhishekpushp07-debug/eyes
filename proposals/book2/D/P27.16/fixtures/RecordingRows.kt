package studio.engine.query

import studio.kernel.ContactId

// Standalone test double. A null speaker and empty text stand for an arrival.
class RecordingRow(val offsetMs: Long, val speaker: ContactId?, val text: String, val mine: Boolean) {
    val isNotification = speaker == null && text.isEmpty() && !mine

    companion object {
        fun notification(time: Long) = RecordingRow(time, null, "", false)
    }
}
