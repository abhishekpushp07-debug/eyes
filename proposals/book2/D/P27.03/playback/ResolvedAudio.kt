package studio.script.compiler

import studio.apps.recorder.play.RecordingPlayback
import studio.apps.recorder.play.RecordingView
import studio.engine.query.RecordingRow
import studio.script.compiler.bind.RecordingAudioBinding as Binding
import studio.script.compiler.resolve.RecordingResolver as R

/** Synthetic adapter. Validate every supplied route before exposing any voiced path. */
internal fun bindPaths(
    thread: String,
    routes: List<Pair<String, List<R.Step>>>,
    voice: Binding.VoiceAsset,
    timing: Binding.Timing,
    limits: Binding.VoiceLimits,
    selectedBranch: String? = null,
    onSelected: (written: RecordingPlayback.Track, voiced: RecordingPlayback.Track) -> Unit = { _, _ -> },
): Binding.Result {
    var selected: RecordingPlayback.Track? = null
    val paths = routes.map { (branch, source) ->
        val steps = source.toList()
        val plan = when (val result = R.resolve(steps)) {
            is R.Invalid -> return Binding.Rejected(result.code, branch)
            is R.Plans -> result
        }
        val take = plan.takes.singleOrNull { it.definition.thread.value == thread }
            ?: return Binding.Rejected("BIND_RECORDING_PATH", branch)
        if (branch == selectedBranch) {
            val rows = take.marks.map { (position, offset) ->
                when (val step = steps[position]) {
                    is R.Line -> RecordingView.Entry(RecordingRow(offset, null, step.text, true),
                        RecordingView.MessageTarget(take.definition.thread, "fixture-$position"))
                    is R.Notice -> RecordingView.Entry(RecordingRow.notification(offset), null)
                    else -> error("Unexpected recording mark")
                }
            }
            selected = RecordingPlayback.Track.finished(rows, take.durationMs)
        }
        val speech = take.marks.mapNotNull { mark ->
            val line = steps[mark.position] as? R.Line ?: return@mapNotNull null
            Binding.SpokenLine(line.text, mark.offsetMs)
        }
        Binding.Path(branch, speech)
    }
    val result = Binding.bind(thread, Binding.Recording(thread, paths), voice, timing, limits)
    val written = selected ?: return result
    if (result !is Binding.Bound) return result
    val marked = result.trackFor(checkNotNull(selectedBranch), written) ?: return result
    var spoken = 0
    val projected = checkNotNull(written.rows).map { entry ->
        val offset = if (entry.selectable) marked.lines[spoken++].markMs else {
            // Keep a notice in source order even when an adjacent line moved past it.
            val before = marked.lines.getOrNull(spoken - 1)?.markMs ?: 0L
            val after = marked.lines.getOrNull(spoken)?.markMs ?: marked.durationMs
            entry.offsetMs.coerceIn(before, after)
        }
        RecordingView.Entry(entry.row.copy(offsetMs = offset), entry.target)
    }
    onSelected(written, RecordingPlayback.Track.finished(projected, marked.durationMs, marked.voicePath))
    return result
}

/** Create once per authorized take. The host keeps this identity with the verified asset. */
internal fun Binding.Bound.trackFor(
    branch: String,
    written: RecordingPlayback.Track? = null,
): RecordingPlayback.Track? {
    val lines = paths[branch] ?: return null
    val captions = lines.map { RecordingPlayback.Caption(it.offsetMs, it.text) }
    val path = RecordingPlayback.VoicePath(thread, branch, voice.id, written)
    return RecordingPlayback.Track(captions, voice.durationMs, path)
}
