package studio.apps.recorder.play

import studio.engine.search.RecordingDestination

/** Call on the selected session's writer. Opening a search result seeks without starting playback. */
internal fun RecordingDestination.openRecording(
    openQuestion: () -> RecordingView.Question?,
    submit: (RecordingView.Request) -> Unit,
): RecordingView {
    val entries = rows.map { row ->
        RecordingView.Entry(row.caption, row.messageId?.let { RecordingView.MessageTarget(thread, it) })
    }
    return RecordingView(entries, writtenLengthMs, openQuestion, submit).also { it.tap(selectedRow) }
}
