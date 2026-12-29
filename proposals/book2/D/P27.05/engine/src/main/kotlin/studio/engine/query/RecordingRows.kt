package studio.engine.query

import studio.kernel.ContactId

data class RecordingRow(
    val offsetMs: Long,
    val speaker: ContactId?,
    val text: String,
    val mine: Boolean,
) {
    // The view supplies "a notification arrived". No sender or preview is stored.
    val isNotification: Boolean
        get() = speaker == null && text.isEmpty() && !mine

    companion object {
        fun notification(offsetMs: Long) = RecordingRow(offsetMs, null, "", false)
    }
}
