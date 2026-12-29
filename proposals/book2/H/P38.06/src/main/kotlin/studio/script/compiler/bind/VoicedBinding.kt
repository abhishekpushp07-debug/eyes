package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.script.model.ir.SpokenMarks

/** Draft compiler pass after script resolution, binding decode and voice asset checks. */
internal object VoicedBinding {
    enum class Kind { VOICE_NOTE, RECORDING, CALL, SCENE, STREAM }
    data class Target(val kind: Kind, val id: String)
    data class Path(val spokenLines: List<Int>, val branch: String? = null)
    data class Group(val startsMs: List<Int>, val branch: String? = null)

    sealed interface Block {
        val target: Target
        val asset: AssetId
        val marks: List<Group>
    }

    data class Voiced(
        override val target: Target,
        override val asset: AssetId,
        override val marks: List<Group>,
    ) : Block

    data class Recording(val thread: String, override val asset: AssetId, override val marks: List<Group>) : Block {
        override val target = Target(Kind.RECORDING, thread)
    }

    data class VoiceNote(val message: String, override val asset: AssetId, val startsMs: List<Int>) : Block {
        override val target = Target(Kind.VOICE_NOTE, message)
        override val marks = listOf(Group(startsMs))
    }

    enum class Issue {
        BIND_VOICED_TARGET,
        BIND_VOICED_DUPLICATE,
        BIND_VOICED_ASSET,
        BIND_VOICED_BRANCH,
        BIND_VOICED_PARTIAL,
        BIND_MARKS_ORDER,
        BIND_MARKS_RANGE,
        BIND_RECORDING_AUDIO_UNMARKED,
        BIND_RECORDING_MARKS_COUNT,
        BIND_VOICE_MARKS_COUNT,
    }

    data class Error(val issue: Issue, val target: Target, val branch: String?)
    data class Result(val voiced: Map<Target, List<SpokenMarks>> = emptyMap(), val error: Error? = null)

    /** Return only overrides. Any error discards the whole batch, including earlier targets. */
    fun compile(
        script: Map<Target, List<Path>>,
        durationMs: Map<AssetId, Int>,
        blocks: List<Block>,
    ): Result {
        val voiced = mutableMapOf<Target, List<SpokenMarks>>()
        for (block in blocks) {
            val target = block.target
            fun reject(issue: Issue, branch: String? = null) = Result(error = Error(issue, target, branch))

            val paths = script[target]
            if (target.id.isBlank() || paths.isNullOrEmpty() || paths.all { it.spokenLines.isEmpty() }) {
                return reject(Issue.BIND_VOICED_TARGET)
            }
            if (target in voiced) return reject(Issue.BIND_VOICED_DUPLICATE)
            val duration = durationMs[block.asset]
            if (duration == null || duration <= 0) return reject(Issue.BIND_VOICED_ASSET)
            val branches = paths.map { it.branch }.toSet()
            val groups = block.marks.associateBy { it.branch }
            if (branches.size != paths.size || (paths.size > 1 && null in branches) ||
                branches.any { it != null && it.isBlank() } ||
                groups.size != block.marks.size || !branches.containsAll(groups.keys)
            ) return reject(Issue.BIND_VOICED_BRANCH)

            val countIssue = when (block) {
                is Recording -> if (block.marks.all { it.startsMs.isEmpty() }) {
                    Issue.BIND_RECORDING_AUDIO_UNMARKED
                } else Issue.BIND_RECORDING_MARKS_COUNT
                is VoiceNote -> Issue.BIND_VOICE_MARKS_COUNT
                is Voiced -> Issue.BIND_VOICED_PARTIAL
            }
            voiced[target] = paths.map { path ->
                val branch = path.branch
                val starts = groups[branch]?.startsMs ?: return reject(countIssue, branch)
                if (starts.size != path.spokenLines.size) return reject(countIssue, branch)
                for (i in starts.indices) {
                    if (starts[i] !in 0 until duration) return reject(Issue.BIND_MARKS_RANGE, branch)
                    if (i > 0 && starts[i] <= starts[i - 1]) return reject(Issue.BIND_MARKS_ORDER, branch)
                }
                SpokenMarks(block.asset, buildList { addAll(starts) }, branch)
            }
        }
        return Result(voiced)
    }
}
