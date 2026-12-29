package studio.script.compiler.bind

/** P27.03 supplies all paths in reveal order. Keep duplicate keys visible until validation. */
internal object RecordingAudioBinding {
    data class SpokenLine(val text: String, val offsetMs: Long)
    data class Recording(val thread: String, val paths: List<Path>)
    data class Path(val branch: String, val lines: List<SpokenLine>)
    data class VoiceAsset(val id: String, val durationMs: Long, val bytes: Long)
    data class VoiceLimits(val maxDurationMs: Long, val maxBytes: Long)
    data class Group(val branch: String, val marks: List<Long>)

    sealed interface Timing {
        data class Shared(val marks: List<Long>) : Timing
        data class ByBranch(val groups: List<Group>) : Timing
    }

    sealed interface Result
    data class Bound(
        val thread: String,
        val voice: VoiceAsset,
        val paths: Map<String, List<SpokenLine>>,
    ) : Result
    data class Rejected(val code: String, val branch: String? = null) : Result

    fun bind(
        thread: String,
        recording: Recording,
        voice: VoiceAsset,
        timing: Timing?,
        limits: VoiceLimits,
    ): Result {
        val invalid = Rejected("BIND_RECORDING_PATH")
        val unmarked = Rejected("BIND_RECORDING_AUDIO_UNMARKED")
        val count = "BIND_RECORDING_MARKS_COUNT"
        if (thread.isBlank() || thread != recording.thread || recording.paths.isEmpty()) return invalid
        val paths = recording.paths.associateBy { it.branch }
        if (paths.size != recording.paths.size || paths.keys.any { it.isBlank() }) return invalid
        if (voice.id.isBlank() || voice.durationMs !in 1L..limits.maxDurationMs ||
            voice.bytes !in 1L..limits.maxBytes) return Rejected("BIND_RECORDING_VOICE_LIMIT")

        val groups = when (timing) {
            null -> return unmarked
            is Timing.Shared -> {
                if (timing.marks.isEmpty()) return unmarked
                paths.mapValues { timing.marks }
            }
            is Timing.ByBranch -> {
                if (timing.groups.all { it.marks.isEmpty() }) return unmarked
                val indexed = timing.groups.associate { it.branch to it.marks }
                if (indexed.size != timing.groups.size || indexed.keys != paths.keys) return Rejected(count)
                indexed
            }
        }
        val resolved = buildMap {
            for ((branch, path) in paths) {
                val marks = groups.getValue(branch)
                if (marks.isEmpty() || marks.size != path.lines.size) return Rejected(count, branch)
                val adjusted = buildList(marks.size) {
                    var previous = -1L
                    val offsets = marks.iterator()
                    for (line in path.lines) {
                        val mark = offsets.next()
                        if (line.text.isBlank()) return Rejected(invalid.code, branch)
                        if (mark <= previous || mark >= voice.durationMs) {
                            return Rejected("BIND_RECORDING_MARKS_RANGE", branch)
                        }
                        add(line.copy(offsetMs = mark))
                        previous = mark
                    }
                }
                put(branch, adjusted)
            }
        }
        return Bound(thread, voice, resolved)
    }
}
