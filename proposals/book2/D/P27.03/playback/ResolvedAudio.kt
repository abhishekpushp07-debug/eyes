package studio.script.compiler

import studio.apps.recorder.play.RecordingPlayback
import studio.script.compiler.bind.RecordingAudioBinding as Binding
import studio.script.compiler.resolve.RecordingResolver as R

/** Synthetic adapter. Validate every supplied route before exposing any voiced path. */
internal fun bindPaths(
    thread: String,
    routes: List<Pair<String, List<R.Step>>>,
    voice: Binding.VoiceAsset,
    timing: Binding.Timing,
    limits: Binding.VoiceLimits,
): Binding.Result {
    val paths = routes.map { (branch, source) ->
        val steps = source.toList()
        val plan = when (val result = R.resolve(steps)) {
            is R.Invalid -> return Binding.Rejected(result.code, branch)
            is R.Plans -> result
        }
        val take = plan.takes.singleOrNull { it.definition.thread.value == thread }
            ?: return Binding.Rejected("BIND_RECORDING_PATH", branch)
        val speech = take.marks.mapNotNull { mark ->
            val line = steps[mark.position] as? R.Line ?: return@mapNotNull null
            Binding.SpokenLine(line.text, mark.offsetMs)
        }
        Binding.Path(branch, speech)
    }
    return Binding.bind(thread, Binding.Recording(thread, paths), voice, timing, limits)
}

/** Create once per authorized take. The host keeps this identity with the verified asset. */
internal fun Binding.Bound.trackFor(branch: String): RecordingPlayback.Track? {
    val lines = paths[branch] ?: return null
    val captions = lines.map { RecordingPlayback.Caption(it.offsetMs, it.text) }
    return RecordingPlayback.Track(captions, voice.durationMs, RecordingPlayback.VoicePath(thread, branch, voice.id))
}
