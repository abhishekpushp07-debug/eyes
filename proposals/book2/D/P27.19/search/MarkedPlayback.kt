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
    val question = openQuestion()
    if (!selected()) return null
    val rows = hit.rows.map { row ->
        RecordingView.Entry(row.caption, row.messageId?.let { RecordingView.MessageTarget(hit.thread, it) })
    }
    val track = RecordingPlayback.Track.finished(rows, hit.writtenLengthMs)
    return Finished(occurrence, track, { openQuestion()?.takeIf { it === question } }, submit, ::selected)
}
