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
    val rows = hit.rows.map { row ->
        RecordingView.Entry(row.caption, row.messageId?.let { RecordingView.MessageTarget(hit.thread, it) })
    }
    val track = RecordingPlayback.Track.finished(rows, hit.writtenLengthMs)
    return openResult(occurrence, hit, track, resolve, openQuestion, submit)
}

/** A bound clip changes the clock. The stopped index still owns every caption and message. */
internal fun RecordingPlayback.Selection.searchResult(
    occurrence: String,
    hit: RecordingDestination,
    written: RecordingPlayback.Track,
    voiced: RecordingPlayback.Track,
    resolve: (String) -> RecordingDestination?,
    openQuestion: () -> RecordingView.Question?,
    submit: (RecordingView.Request) -> Unit,
): RecordingPlayback.Selection.Finished? {
    val original = written.rows ?: return null
    val marked = voiced.rows ?: return null
    val path = voiced.voicePath ?: return null
    if (path.written !== written || path.thread != hit.thread.value || !voiced.hasVoiceMarks) return null
    if (hit.writtenLengthMs != written.durationMs || hit.rows.size != original.size || marked.size != original.size ||
        written.voicePath != null) return null
    var previous = 0L
    for ((i, row) in hit.rows.withIndex()) {
        val source = original[i]
        val projected = marked[i]
        // Equal captions and even equal message IDs can occur on sibling paths.
        if (row.caption !== source.row || row.messageId != source.target?.messageId ||
            source.target?.let { it.thread != hit.thread } == true || projected.target !== source.target ||
            projected.offsetMs !in previous..voiced.durationMs ||
            projected.row != row.caption.copy(offsetMs = projected.offsetMs)) return null
        previous = projected.offsetMs
    }
    return openResult(occurrence, hit, voiced, resolve, openQuestion, submit)
}

private fun RecordingPlayback.Selection.openResult(
    occurrence: String,
    hit: RecordingDestination,
    track: RecordingPlayback.Track,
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
    return Finished(occurrence, track, ::retainedQuestion, submit, ::selected)
}
