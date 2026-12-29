package studio.apps.recorder.play

import studio.engine.search.RecordingDestination

/** Resolve this occurrence against the writer's currently selected index, never a saved screen. */
internal fun RecordingPlayback.Selection.searchResult(
    occurrence: String,
    hit: RecordingDestination,
    resolve: (String) -> RecordingDestination?,
    openQuestion: () -> RecordingView.Question?,
    submit: (RecordingView.Request) -> Unit,
): RecordingPlayback.Selection.Finished? {
    fun selected(): Boolean {
        val current = resolve(occurrence) ?: return false
        return current.rows === hit.rows && current.selectedRow == hit.selectedRow
    }
    if (!selected()) return null
    var question = openQuestion()
    if (!selected()) return null
    fun retainedQuestion(): RecordingView.Question? {
        // Once detached, neither a restored screen nor a late read may reattach the old opening.
        if (question != null && openQuestion() !== question) question = null
        return question
    }
    val rows = hit.rows.map { row ->
        RecordingView.Entry(row.caption, row.messageId?.let { RecordingView.MessageTarget(hit.thread, it) })
    }
    val track = RecordingPlayback.Track.finished(rows, hit.writtenLengthMs)
    return Finished(occurrence, track, ::retainedQuestion, submit, ::selected)
}
